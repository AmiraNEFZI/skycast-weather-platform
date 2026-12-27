# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2,id=skycast-m2,sharing=locked \
    mvn -B -ntp clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S skycast && adduser -S skycast -G skycast
COPY --from=build /workspace/target/weather-history-analytics-service-0.0.1-SNAPSHOT.jar /app/app.jar
USER skycast
EXPOSE 9087
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
