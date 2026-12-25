# MS6 — Air Quality & UV Service

Microservice Spring Boot de récupération, stockage et consultation des indicateurs de qualité de l’air et UV.

## Technologies

- Spring Boot
- Java 17
- InfluxDB
- Open-Meteo
- Eureka
- OpenFeign
- RabbitMQ
- Keycloak/JWT
- Swagger/OpenAPI

## Démarrage

Variables nécessaires :

```powershell
$env:INFLUXDB_TOKEN="TOKEN_INFLUXDB"
$env:KEYCLOAK_ISSUER_URI="http://localhost:8080/realms/SkyCast"

## Exécution Docker

Construire l’image :

```powershell
docker build -t skycast-ms6:1.0 ./Backend/air-quality-uv-service