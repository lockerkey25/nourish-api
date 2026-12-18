pipeline {
    agent any

    environment {
        IMAGE_NAME = "nourish-api:local"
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
            }
        }

        stage('Build & test') {
            steps {
                sh './mvnw --batch-mode -q clean package -DskipTests'
                // Tests need Testcontainers/Docker-in-Docker; skipped for now, same as the
                // manual deployment. Re-enable once a test runner with Docker access exists.
            }
        }

        stage('Docker build') {
            steps {
                sh "docker build -t ${IMAGE_NAME} ."
            }
        }

        stage('Import into k3s') {
            steps {
                // No image registry yet: build locally and import straight into containerd,
                // the same way the manual deployment did.
                sh "docker save ${IMAGE_NAME} | k3s ctr images import -"
            }
        }

        stage('Deploy (helm upgrade)') {
            steps {
                sh """
                    helm upgrade ${HELM_RELEASE} ${CHART_DIR} \
                      -f ${VALUES_SECRETS} \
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
