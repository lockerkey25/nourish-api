# Builds the Nourish API into a small image that runs anywhere Docker runs, including Azure.
#
# Two stages: the first has the full JDK and Maven to compile; the second has only the
# runtime plus the finished jar, so the final image is smaller and has no build tools.
#
#   docker build -t nourish-api .
#   docker run -p 8000:8000 -e DATABASE_URL=jdbc:postgresql://host:5432/nourish ... nourish-api

# ---- stage 1: build ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# Copy only what the dependency download needs first. Docker caches each step, so as long as
# pom.xml is unchanged this slow step is skipped on the next build.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw --batch-mode -q dependency:go-offline

COPY src src
# Tests run in CI. They need Docker themselves (Testcontainers), which is not available here.
RUN ./mvnw --batch-mode -q package -DskipTests

# ---- stage 2: run ----
# A Debian-based JRE, not Alpine: the photo code uses Java's imaging libraries, which want
# the usual system libraries that Alpine leaves out.
FROM eclipse-temurin:21-jre
WORKDIR /app

# Do not run as root. If the app were ever broken into, it would have fewer rights.
RUN useradd --system --create-home --uid 10001 nourish
USER nourish

COPY --from=build /build/target/*.jar app.jar

# The folder where answers from the AI are saved. The container's own disk is wiped when it
# restarts, so on Azure this should be a mounted volume if the saved answers matter.
ENV NOURISH_CACHE_DIR=/tmp/nourish-cache

EXPOSE 8000
# Container-aware memory sizing: use at most 75% of the memory the container is given.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
