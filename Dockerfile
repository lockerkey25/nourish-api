# ---- build stage ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Cache dependencies separately from source so code changes don't re-download the world.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline

COPY src src
RUN ./mvnw --batch-mode -q clean package -DskipTests

# ---- runtime stage ----
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as a non-root, unprivileged user (mirrors the systemd deployment's 'nourish' user).
RUN groupadd --system nourish && useradd --system --gid nourish --no-create-home nourish \
    && mkdir -p /var/lib/nourish-api/cache \
    && chown -R nourish:nourish /var/lib/nourish-api

COPY --from=build /app/target/*.jar /app/nourish-api.jar
RUN chown nourish:nourish /app/nourish-api.jar

USER nourish
WORKDIR /var/lib/nourish-api
EXPOSE 8000

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/nourish-api.jar"]
