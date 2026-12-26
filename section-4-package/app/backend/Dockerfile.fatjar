# Builds the backend into a container image. Run from the backend folder:
#   docker build -t login-app .
# Stage 1 compiles with a full JDK; stage 2 keeps only a Java runtime and the jar, so the image is smaller.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# Copy the build files first and download dependencies: Docker caches this step until pom.xml changes.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src src
# Optional Maven profiles, e.g. docker build --build-arg MAVEN_PROFILES=gcp .
ARG MAVEN_PROFILES=""
RUN ./mvnw -B -q package -DskipTests ${MAVEN_PROFILES:+-P$MAVEN_PROFILES}

FROM eclipse-temurin:21-jre
# Run as a normal user, not root, so a bug in the app cannot change the whole container.
RUN useradd --system --uid 10001 app
WORKDIR /app
COPY --from=build /app/target/login-app.jar app.jar
USER app
# Let the heap use up to 75% of the container's memory limit (the default is only 25%).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
