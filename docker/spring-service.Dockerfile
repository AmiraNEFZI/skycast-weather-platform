# syntax=docker/dockerfile:1
# Dockerfile commun pour Eureka, la Gateway et MS1.
# Il est utilise par docker-compose.yml : rien n'est ajoute dans leurs dossiers.
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2,id=skycast-m2,sharing=locked \
    mvn -B -ntp clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
