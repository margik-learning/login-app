FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY . .
RUN ./mvnw -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/login-app.jar /tmp/login-app.jar
RUN java -Djarmode=tools -jar /tmp/login-app.jar extract --destination /app && rm /tmp/login-app.jar
# Training run: starts the app once with no database and records the classes it loaded into app.jsa
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
    -Dspring.datasource.url=jdbc:postgresql://localhost:5432/none -Dspring.datasource.username=x \
    -Dspring.datasource.password=x -Dspring.flyway.enabled=false \
    -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect -jar login-app.jar
RUN useradd --system --uid 10001 app
USER app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75" SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-jar", "login-app.jar"]
