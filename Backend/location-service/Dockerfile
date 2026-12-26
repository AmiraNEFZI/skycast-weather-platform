# ---------- Build stage ----------
FROM maven:3.9.4-eclipse-temurin-17 AS build

WORKDIR /app

# Cache Maven dependencies before copying the sources
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests clean package

# ---------- Runtime stage ----------
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

RUN addgroup -S skycast && adduser -S -G skycast skycast

COPY --from=build /app/target/ms1-0.0.1-SNAPSHOT.jar app.jar

USER skycast

EXPOSE 8081

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=5 \
  CMD wget -q --spider http://localhost:8081/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
