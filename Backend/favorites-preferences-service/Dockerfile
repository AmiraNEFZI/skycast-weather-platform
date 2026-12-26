# syntax=docker/dockerfile:1
# ---------- Etape 1 : generation du .jar (equivalent de "mvn clean install") ----------
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Le cache garde les dependances Maven entre deux builds
RUN --mount=type=cache,target=/root/.m2,id=skycast-m2,sharing=locked \
    mvn -B -ntp clean package -DskipTests

# ---------- Etape 2 : image finale, legere (JRE seulement) ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/favorites-preferences-service-1.0.0.jar app.jar

EXPOSE 8084

# Le context-path de MS4 est /api
HEALTHCHECK --interval=10s --timeout=5s --start-period=240s --retries=10 \
  CMD wget -q -O /dev/null http://127.0.0.1:8084/api/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
