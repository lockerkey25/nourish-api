pipeline {
    agent any

    environment {
        IMAGE_REPO = "nourish-api"
        HELM_RELEASE = "nourish"
        CHART_DIR = "/home/ubuntu/projects/nourish/nourish-chart"
        VALUES_SECRETS = "/home/ubuntu/projects/nourish/nourish-chart/values-secrets.yaml"
        KUBECONFIG = "/etc/rancher/k3s/k3s.yaml"
    }

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                script {
                    // Unique tag per build (git short SHA). A mutable tag like ":local" lets
                    // Kubernetes think nothing changed on the next helm upgrade (the Deployment
                    // spec is textually identical), so it never recreates the Pod even though
                    // the image content behind the tag changed. A new tag each build forces a
                    // real rollout.
                    env.IMAGE_TAG = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim()
                    env.IMAGE_NAME = "${IMAGE_REPO}:${IMAGE_TAG}"
                }
            }
        }

        stage('Unit & functional tests') {
            steps {
                // Integration tests use Testcontainers, which needs real Docker access - Jenkins
                // has the host's docker.sock mounted, so this runs a genuine PostgreSQL
                // container per test class (not skipped, unlike the old manual deploy flow).
                sh './mvnw --batch-mode clean test'
            }
            post {
                always {
                    // Publish results even if tests failed, so the failure is visible in Jenkins
                    // rather than just in the raw console log.
                    junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: false
                }
            }
        }

        stage('Package') {
            steps {
                // Tests already ran and passed above; skip them here to avoid running twice.
                sh './mvnw --batch-mode -q package -DskipTests'
            }
        }

        stage('Docker build') {
            steps {
                sh "docker build -t ${IMAGE_NAME} ."
            }
        }

        stage('Import into k3s') {
            steps {
                // Must import into containerd's "k8s.io" namespace - that's the one kubelet/CRI
                // actually reads from. The default namespace ("k3s ctr images import" with no
                // -n) is a different store that Kubernetes never looks at.
                sh "docker save ${IMAGE_NAME} | k3s ctr -n k8s.io images import -"
            }
        }

        stage('Deploy (helm upgrade)') {
            steps {
                sh """
                    helm upgrade ${HELM_RELEASE} ${CHART_DIR} \
                      -f ${VALUES_SECRETS} \
                      --set backend.image=${IMAGE_NAME} \
                      --wait --timeout 180s
                """
            }
        }

        stage('Verify') {
            steps {
                sh '''
                    sleep 5
                    curl -sf https://yiyi-cloud.duckdns.org/actuator/health
                    echo
                    curl -sf https://yiyi-cloud.duckdns.org/api/health
                    echo
                '''
            }
        }
    }

    post {
        failure {
            echo 'Build or deploy failed - k3s still runs the previously deployed revision (helm upgrade only replaces the Deployment on success of this pipeline reaching that stage).'
        }
        always {
            sh 'docker image prune -f --filter "label=stage=build" || true'
        }
    }
}
