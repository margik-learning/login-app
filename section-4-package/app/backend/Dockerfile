# syntax=docker/dockerfile:1
# The login app's Dockerfile, packaged for fast-deploy platforms (pathway section 4).
# Run these from the backend folder:
#   docker build -t login-app .
#   docker run -p 8080:8080 --env-file ../.env login-app
# The same image runs all three jobs: APP_ROLE=web (default), APP_ROLE=worker or APP_ROLE=cleanup.

# ---------- Stage 1: build the jar, using the full JDK ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# 1. Copy only the files that list the libraries, then download them.
#    Docker reuses this step until pom.xml changes, so most rebuilds skip the download.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
# 2. Copy the source code and build the jar (tests run in CI, not here).
COPY src/ src/
ARG MAVEN_PROFILES=""
RUN ./mvnw -B -q package -DskipTests ${MAVEN_PROFILES:+-P$MAVEN_PROFILES}
# 3. Split the jar into layers: libraries (change rarely) and our own classes (change often).
RUN java -Djarmode=tools -jar target/login-app.jar extract --layers --launcher --destination extracted

# ---------- Stage 2: run it, using only the smaller JRE ----------
FROM eclipse-temurin:21-jre
# Run as an ordinary user, not root.
RUN useradd --system --uid 10001 app
WORKDIR /app
# Least-changing layer first, so a code change only replaces the last, small layer.
COPY --from=build /app/extracted/dependencies/ ./
COPY --from=build /app/extracted/spring-boot-loader/ ./
COPY --from=build /app/extracted/snapshot-dependencies/ ./
COPY --from=build /app/extracted/application/ ./
USER app
# Let the heap use up to 75% of the container's memory limit (the default is 25%).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENV SPRING_PROFILES_ACTIVE=prod
# Documentation only: the app listens on $PORT, or 8080 when PORT is not set.
EXPOSE 8080
# Exec form (a JSON list): Java itself is process 1 and receives the platform's stop signal.
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
