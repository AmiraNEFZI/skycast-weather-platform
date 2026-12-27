# MS3 Forecast Service

**Production-ready weather forecast microservice for SkyCast platform.**

> **Branch:** `ilef` | **Status:** ✅ Ready | **Port:** 8033

---

## Quick Start (5 minutes)

```bash
# Clone branch
git fetch origin ilef:ilef
git checkout ilef
cd Backend/forecast-service

# Prerequisites: Ensure these are running
- PostgreSQL (5432) - For Keycloak
- Keycloak (8080) - For JWT
- MongoDB (27017) - For forecast data
- RabbitMQ (5672) - For events
- Eureka (8761) - For service discovery

# Build & Run
./mvnw clean package -DskipTests
java -jar target/forecast-service-1.0.0.jar

# Verify running
curl http://localhost:8033/actuator/health
# Should return: {"status":"UP"}
```

---

## What MS3 Does

MS3 (Forecast Service) manages weather forecasts:

- **Fetches** data from OpenMeteo API based on city coordinates
- **Stores** hourly & daily forecasts in MongoDB
- **Auto-syncs** on-demand when users select cities (via REST API)
- **Refreshes** periodically every 3 hours for active cities
- **Publishes** `previsions.actualisees` event when forecasts update (RabbitMQ)
- **Provides** REST API for public weather consultation
- **Manages** sync configurations per city

---

## REST API Endpoints

### Public (No Authentication Required)

```bash
# Get current weather for a city
GET /api/forecasts/actuelle/{villeId}
Response:
{
  "villeId": "8",
  "cityName": "Nabeul",
  "temperature": 9.6,
  "relativeHumidity": 87,
  "windSpeed": 7.9,
  "condition": "ENSOLEILLE",
  "observationTime": "2026-12-27T04:00:00Z"
}

# Get hourly forecasts (24-168 hours)
GET /api/forecasts/horaires/{villeId}
Response: Array of {dateHeure, temperature, probabilitePluie, condition}

# Get daily forecasts (7+ days)
GET /api/forecasts/quotidiennes/{villeId}
Response: Array of {date, temperatureMin, temperatureMax, condition}
```

**Behavior:**
- If no data exists → automatically triggers sync → returns data
- If sync fails → returns 503 Service Unavailable
- If city invalid → returns 404 Not Found

### Admin (JWT + admin role required)

```bash
# Force synchronization for a city
POST /api/admin/sync/{villeId}
Header: Authorization: Bearer <jwt_token>
Response: 204 No Content

# List all sync configurations
GET /api/admin/sync-configs
Header: Authorization: Bearer <jwt_token>
Response: Array of ConfigurationSynchronisation objects
```

---

## Service Dependencies

**Must be running:**

| Service | Port | Used For |
|---------|------|----------|
| Eureka | 8761 | Service registration & discovery |
| RabbitMQ | 5672 | Event publishing |
| MongoDB | 27017 | Forecast storage |
| MS1 | 8081 | City verification & coordinates |
| Keycloak | 8080 | JWT validation for admin endpoints |

**Optional:**
- Gateway (8085) - For routing from frontend (can call MS3 directly)

---

## RabbitMQ Integration

### Publishes (After Sync)

**Event:** `previsions.actualisees`  
**Exchange:** `skycast.events` (topic)  
**Consumer:** MS5 (Alerts service) on queue `ms5.previsions-actualisees.queue`

```json
{
  "cityId": 8,
  "villeId": "8",
  "cityName": "Nabeul",
  "synchroniseLe": "2026-12-27T03:04:48Z",
  "nombrePrevisionsHoraires": 168,
  "nombrePrevisionsQuotidiennes": 7,
  "occurredAt": "2026-12-27T03:04:48Z"
}
```

### Consumes (Auto-Config)

**Event:** `location.city.stored`  
**From:** MS1 (Location service)  
**Queue:** `ms3.location-city-stored.queue`  
**Action:** Auto-creates sync config for new cities

---

## Database Schema (MongoDB)

**Database:** `forecast_db`

**Collections:**

```javascript
// Hourly forecasts
db.prevision_horaires.insertOne({
  villeId: "8",
  dateHeure: ISODate("2026-12-27T10:00:00"),
  temperature: 9.6,
  probabilitePluie: 42,
  condition: "ENSOLEILLE",
  source: "OPEN_METEO",
  modifieLe: ISODate("2026-12-27T03:04:48Z")
})

// Daily forecasts
db.prevision_quotidiennes.insertOne({
  villeId: "8",
  date: LocalDate("2026-12-27"),
  temperatureMin: 8.2,
  temperatureMax: 15.3,
  condition: "ENSOLEILLE",
  source: "OPEN_METEO",
  modifieLe: ISODate("2026-12-27T03:04:48Z")
})

// Current weather (cached)
db.current_weather.insertOne({
  villeId: "8",
  temperature: 9.6,
  relativeHumidity: 87,
  windSpeed: 7.9,
  condition: "ENSOLEILLE",
  observationTime: ISODate("2026-12-27T04:00:00Z"),
  cachedAt: ISODate("2026-12-27T03:04:48Z")
})

// Sync configuration
db.configuration_synchronisations.insertOne({
  villeId: "8",
  active: true,
  frequenceHeures: 3,
  joursPrevision: 7,
  derniereSynchro: ISODate("2026-12-27T03:04:48Z"),
  statutDerniereSynchro: "SUCCES",
  modifiePar: "system-auto"
})
```

---

## Configuration

### application.properties

```properties
# Service
server.port=8033                    # Fixed - DO NOT CHANGE
spring.application.name=forecast-service

# MongoDB
spring.data.mongodb.uri=mongodb://localhost:27017/forecast_db

# Eureka (Service Discovery)
eureka.client.service-url.defaultZone=http://localhost:8761/eureka
eureka.instance.lease-renewal-interval-in-seconds=10
eureka.instance.lease-expiration-duration-in-seconds=30

# RabbitMQ (Events)
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest
spring.rabbitmq.listener.simple.default-requeue-rejected=false

# Keycloak (JWT)
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8080/realms/SkyCast
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs

# Feign Timeouts
feign.client.config.default.connectTimeout=2000
feign.client.config.default.readTimeout=5000

# Scheduler
app.scheduler.sync.enabled=true
```

### Environment Variables (Docker/CI)

```bash
MONGODB_URI=mongodb://mongo-host:27017/forecast_db
EUREKA_URL=http://eureka-host:8761/eureka
RABBITMQ_HOST=rabbitmq-host
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest
KEYCLOAK_ISSUER_URI=http://keycloak-host:8080/realms/SkyCast
KEYCLOAK_JWK_SET_URI=http://keycloak-host:8080/realms/SkyCast/protocol/openid-connect/certs
```

---

## How It Works

### On-Demand Sync (User Selects City)

```
1. Frontend: GET /api/forecasts/actuelle/8 (via Gateway)
2. MS3 Controller: Check MongoDB for data
3. If NO data:
   a. Acquire lock (mutex per city)
   b. Create sync config (verify city in MS1)
   c. Call OpenMeteo API with coordinates
   d. Parse & save forecasts to MongoDB
   e. Publish previsions.actualisees event
4. Return data to frontend
```

**Key Features:**
- Mutex prevents duplicate syncs from concurrent requests
- Idempotent (safe to call multiple times)
- Non-blocking (async event publishing)

### Scheduled Sync (Periodic)

```
1. At startup + 2 seconds delay
2. Every 3 hours:
   a. Find all active sync configs
   b. Check if due (now > lastSync + frequenceHeures)
   c. Sync each due city
   d. Continue even if one fails
3. Retry cities with status ECHEC on next run
```

---

## Error Handling

| Scenario | Response | Action |
|----------|----------|--------|
| City not found (non-numeric) | 404 | No sync attempted |
| City doesn't exist in MS1 | 404 | No sync config created |
| OpenMeteo API down | 503 | Mark ECHEC, retry on next sync |
| MongoDB down | 503 | Can't save data |
| MS1 unreachable | 503 | Can't verify city |
| RabbitMQ down | 200 (warning logged) | Sync continues, event not sent |

---

## Integration with Other Services

### MS1 (Location Service)

**Called by MS3 for:**
- Verify city exists
- Get city coordinates (latitude, longitude)
- Get city timezone

**Feign client:**
```java
@FeignClient(name = "location-service")
public interface MS1LocationClient {
    @GetMapping("/api/villes/{id}")
    VilleDto getVilleById(@PathVariable Long id);
}
```

### MS5 (Alerts Service)

**Receives from MS3:**
- Event: `previsions.actualisees` on RabbitMQ

**Calls back to MS3:**
- GET `/api/forecasts/horaires/{villeId}` - Fetch hourly data
- GET `/api/forecasts/actuelle/{villeId}` - Fetch current data

**Contract:** MS5 applies thresholds and creates alerts based on forecast data

### Gateway

**Routes to MS3:**
```
GET /api/forecasts/** → lb://forecast-service:8033/api/forecasts/**
```

---

## Testing

### Manual API Testing

```bash
# Check if running
curl http://localhost:8033/actuator/health

# Test public endpoint (no auth)
curl http://localhost:8033/api/forecasts/actuelle/8

# Test admin endpoint (requires JWT)
curl -H "Authorization: Bearer <jwt_token>" \
  http://localhost:8033/api/admin/sync-configs
```

### Test via Gateway

```bash
# Frontend uses gateway
curl http://localhost:8085/api/forecasts/actuelle/8
```

### Unit Tests

```bash
./mvnw test
```

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| Port 8033 in use | Kill process: `netstat -ano \| findstr :8033` |
| Eureka not responding | Start Eureka on 8761, wait 30s for registration |
| MongoDB connection failed | Start MongoDB on 27017: `mongosh localhost:27017` |
| No data returned (503) | Check OpenMeteo API reachable, check MS1 is up |
| RabbitMQ connection fails | Start RabbitMQ, check UI: `http://localhost:15672` |
| JWT validation fails (401) | Re-authenticate, get new JWT token from Keycloak |

---

## Deployment

### Docker

Avec la stack complete du depot :

```bash
docker compose --profile ms3 up -d --build
```

Cela demarre `mongodb-ms3` (port hote `27019`) et `ms3-forecast` (port `8033`) avec les variables Eureka/RabbitMQ/Keycloak de `docker-compose.yml`.

```dockerfile
FROM openjdk:17-slim
COPY target/forecast-service-1.0.0.jar app.jar
EXPOSE 8033
ENTRYPOINT ["java", "-jar", "app.jar"]
```

```bash
docker build -t ms3:1.0 .
docker run -p 8033:8033 \
  -e MONGODB_URI=mongodb://mongo:27017/forecast_db \
  -e EUREKA_URL=http://eureka:8761/eureka \
  -e RABBITMQ_HOST=rabbitmq \
  ms3:1.0
```

### Kubernetes

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: forecast-service
spec:
  replicas: 2
  selector:
    matchLabels:
      app: forecast-service
  template:
    metadata:
      labels:
        app: forecast-service
    spec:
      containers:
      - name: forecast-service
        image: ms3:1.0
        ports:
        - containerPort: 8033
        env:
        - name: EUREKA_URL
          value: http://eureka:8761/eureka
        - name: MONGODB_URI
          value: mongodb://mongodb:27017/forecast_db
```

---

## Code Structure

```
src/main/java/com/skycast/forecastservice/
├── ForecastServiceApplication.java       # Main entry point
├── controller/
│   └── ForecastPublicController.java     # REST endpoints
├── service/
│   ├── SynchronisationService.java       # Core sync logic
│   ├── ConcurrentSyncService.java        # Mutex per city
│   ├── ConfigurationSynchronisationService.java
│   ├── PrevisionHoraireService.java
│   ├── PrevisionQuotidienneService.java
│   ├── CurrentWeatherService.java
│   ├── VilleService.java                 # MS1 integration
│   └── ActivityPlanifieeService.java
├── messaging/
│   ├── LocationCityStoredListener.java   # RabbitMQ listener
│   └── event/
│       ├── PrevisionsActualiseesEvent.java
│       └── LocationCityStoredEvent.java
├── scheduler/
│   └── AutoSyncScheduler.java            # Periodic sync
├── client/
│   ├── MS1LocationClient.java            # Feign to MS1
│   └── dto/VilleDto.java
├── config/
│   ├── RabbitMQConfig.java
│   ├── SecurityConfig.java
│   └── FeignConfig.java
├── document/
│   ├── PrevisionHoraire.java
│   ├── PrevisionQuotidienne.java
│   ├── CurrentWeather.java
│   └── ConfigurationSynchronisation.java
├── repository/
│   ├── PrevisionHoraireRepository.java
│   ├── PrevisionQuotidienneRepository.java
│   └── ConfigurationSynchronisationRepository.java
├── exception/
│   ├── ResourceNotFoundException.java
│   ├── ServiceUnavailableException.java
│   └── BadGatewayException.java
└── dto/
    ├── request/
    └── response/
```

---

## Important Notes

### DO NOT CHANGE

- ❌ Port 8033 (hardcoded, fixed)
- ❌ Service name `forecast-service` (Eureka discovery)
- ❌ Exchange name `skycast.events` (team contract)

### Safe to Configure

- ✅ MongoDB URI (env var MONGODB_URI)
- ✅ Eureka URL (env var EUREKA_URL)
- ✅ RabbitMQ credentials (env vars)
- ✅ Feign timeouts (application.properties)

---

## Performance

| Metric | Value |
|--------|-------|
| API response (cached) | < 100ms |
| Auto-sync latency | 1-2 seconds |
| Sync interval | 3 hours |
| Concurrent syncs per city | 1 (mutex) |
| Event publishing | < 100ms |

---

## Security

**Public endpoints:** No authentication
- `GET /api/forecasts/actuelle/{villeId}`
- `GET /api/forecasts/horaires/{villeId}`
- `GET /api/forecasts/quotidiennes/{villeId}`

**Admin endpoints:** JWT + admin role required
- `POST /api/admin/sync/{villeId}`
- `GET /api/admin/sync-configs`

JWT validation via Keycloak (8080)

---

## Git Information

**Branch:** `ilef`

**Latest commit:** Auto-sync implementation + frontend integration

**To pull:**
```bash
git fetch origin ilef:ilef
git checkout ilef
```

---

## Support

**Questions?** Ask in team chat or check `/api/admin/sync-configs` endpoint details above.

---

**Version:** 1.0.0  
**Status:** ✅ Production Ready  
**Last Updated:** 2026-12-27
