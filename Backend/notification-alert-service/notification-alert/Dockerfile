# Build MS5 with the same Java major version as the Maven project.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S skycast && adduser -S skycast -G skycast
COPY --from=build /workspace/target/notification-alert-0.0.1-SNAPSHOT.jar /app/app.jar
USER skycast
EXPOSE 8095
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
