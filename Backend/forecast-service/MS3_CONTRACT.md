# MS3 Forecast Service - Team Contract

**Version:** 1.0.0  
**Last Updated:** 2026-12-27  
**Author:** Ilef  
**Branch:** `ilef`  
**Status:** ✅ Production Ready

---

## 1. SERVICE OVERVIEW

**MS3 (Forecast Service)** manages weather forecast data for all cities in SkyCast. It automatically synchronizes with OpenMeteo API and publishes events when forecasts update.

### Responsibilities
- Fetch weather data from OpenMeteo API
- Store forecasts in MongoDB
- Provide REST API for public weather consultation
- Auto-sync on-demand (when user selects city)
- Periodic refresh (every 3 hours for stale data)
- Publish forecast update events to alert system (MS5)
- Manage sync configurations per city

---

## 2. PORTS & SERVICE DISCOVERY

| Property | Value |
|----------|-------|
| **Port** | `8033` (hardcoded, NOT configurable) |
| **Eureka Name** | `forecast-service` |
| **Eureka URL** | `http://localhost:8761/eureka` |
| **Gateway Access** | `http://localhost:8085/api/forecasts/**` |
| **Direct Access** | `http://localhost:8033/api/forecasts/**` |

**Important:** Port 8033 is fixed and must not be changed. Update your gateway routes if needed, but MS3 always runs on 8033.

---

## 3. DATABASE

### MongoDB

**URI:** `mongodb://localhost:27017/forecast_db`

**Collections:**
- `prevision_horaires` - Hourly forecasts (24-168 hours)
- `prevision_quotidiennes` - Daily forecasts (7+ days)
- `current_weather` - Current conditions (cached 10 min)
- `configuration_synchronisations` - Sync configs per city

**Data Model:**

```javascript
// Prevision Horaire
{
  _id: ObjectId,
  villeId: "8",
  dateHeure: ISODate("2026-12-27T10:00:00"),  // Local time, no timezone
  temperature: 9.6,                            // Celsius
  probabilitePluie: 42,                        // 0-100%
  condition: "ENSOLEILLE",
  source: "OPEN_METEO",
  modifieLe: ISODate("2026-12-27T03:04:48Z")
}

// Prevision Quotidienne
{
  _id: ObjectId,
  villeId: "8",
  date: LocalDate("2026-12-27"),
  temperatureMin: 8.2,
  temperatureMax: 15.3,
  condition: "ENSOLEILLE",
  source: "OPEN_METEO",
  modifieLe: ISODate("2026-12-27T03:04:48Z")
}

// Current Weather
{
  _id: ObjectId,
  villeId: "8",
  temperature: 9.6,
  relativeHumidity: 87,
  windSpeed: 7.9,
  weatherCode: 0,
  condition: "ENSOLEILLE",
  observationTime: ISODate("2026-12-27T04:00:00Z"),
  cachedAt: ISODate("2026-12-27T03:04:48.973851Z")
}

// Configuration Synchronisation
{
  _id: ObjectId,
  villeId: "8",
  active: true,
  frequenceHeures: 3,
  joursPrevision: 7,
  derniereSynchro: ISODate("2026-12-27T03:04:48Z"),
  statutDerniereSynchro: "SUCCES",
  modifiePar: "system-auto"
}
```

---

## 4. REST API (PUBLIC)

### GET /api/forecasts/actuelle/{villeId}

**Description:** Get current weather for a city

**Parameters:**
- `villeId` (path): City ID as string (e.g., "8" for Nabeul)

**Response (200):**
```json
{
  "villeId": "8",
  "cityName": "Nabeul",
  "temperature": 9.6,
  "relativeHumidity": 87,
  "windSpeed": 7.9,
  "weatherCode": 0,
  "condition": "ENSOLEILLE",
  "observationTime": "2026-12-27T04:00:00Z",
  "cachedAt": "2026-12-27T03:04:48.973851100Z"
}
```

**Behavior:**
- If no data: triggers auto-sync, then returns data
- If sync fails: returns 503 Service Unavailable
- If city invalid (non-numeric): returns 404 Not Found

---

### GET /api/forecasts/horaires/{villeId}

**Description:** Get hourly forecasts for 24-168 hours

**Parameters:**
- `villeId` (path): City ID as string

**Response (200):**
```json
[
  {
    "id": "507f1f77bcf86cd799439011",
    "villeId": "8",
    "dateHeure": "2026-12-27T10:00:00",
    "temperature": 10.2,
    "probabilitePluie": 15,
    "condition": "PARTIELLEMENT_NUAGEUX",
    "source": "OPEN_METEO",
    "modifieLe": "2026-12-27T03:04:48Z"
  },
  ...
]
```

**Behavior:**
- If no data: triggers auto-sync, then returns hourly list
- If sync fails: returns 503 Service Unavailable
- May include past hours: filtering done by frontend
- Sorted by dateHeure ascending

---

### GET /api/forecasts/quotidiennes/{villeId}

**Description:** Get daily forecasts for 7+ days

**Parameters:**
- `villeId` (path): City ID as string

**Response (200):**
```json
[
  {
    "id": "507f1f77bcf86cd799439012",
    "villeId": "8",
    "date": "2026-12-27",
    "temperatureMin": 8.2,
    "temperatureMax": 15.3,
    "condition": "ENSOLEILLE",
    "source": "OPEN_METEO",
    "modifieLe": "2026-12-27T03:04:48Z"
  },
  ...
]
```

**Behavior:**
- If no data: triggers auto-sync, then returns daily list
- If sync fails: returns 503 Service Unavailable
- Sorted by date ascending

---

## 5. REST API (ADMIN, JWT + Role Required)

### POST /api/admin/sync/{villeId}

**Description:** Force immediate synchronization for a city

**Auth Required:** `role:admin`, JWT token

**Parameters:**
- `villeId` (path): City ID as string

**Response (204):** No content (sync triggered async)

**Behavior:**
- Creates sync config if missing
- Fetches from OpenMeteo immediately
- Returns immediately (async sync)
- Publishes `previsions.actualisees` event when complete

---

### GET /api/admin/sync-configs

**Description:** List all sync configurations

**Auth Required:** `role:admin`, JWT token

**Response (200):**
```json
[
  {
    "id": "507f1f77bcf86cd799439013",
    "villeId": "8",
    "active": true,
    "frequenceHeures": 3,
    "joursPrevision": 7,
    "derniereSynchro": "2026-12-27T03:04:48Z",
    "statutDerniereSynchro": "SUCCES",
    "modifiePar": "system-auto"
  },
  ...
]
```

---

### PUT /api/admin/sync-configs/{id}

**Description:** Update sync configuration

**Auth Required:** `role:admin`, JWT token

**Request Body:**
```json
{
  "active": true,
  "frequenceHeures": 6,
  "joursPrevision": 10
}
```

**Response (200):** Updated config

---

## 6. SERVICE DEPENDENCIES

### Internal Dependencies (Must be running)

| Service | Port | Used for | Failure Impact |
|---------|------|----------|-----------------|
| Eureka | 8761 | Service registration & discovery | Can't register, can't reach other MSs |
| RabbitMQ | 5672 | Publish events | Events not sent to MS5, but sync continues |
| MongoDB | 27017 | Store forecasts | 503 Service Unavailable |
| MS1 (Location) | 8081 | Verify cities, get coordinates | Can't create new sync configs, 404 |
| Keycloak | 8080 | Validate JWT tokens | Admin endpoints return 401 |

### External Dependencies

| Service | Used for | Failure Impact |
|---------|----------|-----------------|
| OpenMeteo API | Fetch real weather data | 503, retried on next sync |
| Internet connection | Reach OpenMeteo | No real data, sync fails gracefully |

---

## 7. RABBITMQ INTEGRATION

### Publishing: previsions.actualisees

**When:** After successful synchronization of a city

**Exchange:** `skycast.events` (topic, durable)

**Routing Key:** `previsions.actualisees`

**Message Format:**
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

**Consumer:** MS5 (Alerts service) listens on `ms5.previsions-actualisees.queue`

### Consuming: location.city.stored

**When:** MS1 creates new city

**Queue:** `ms3.location-city-stored.queue` (auto-created by MS3)

**Binding:** `location.city.stored` routing key

**Action:** Auto-create sync config for new city

---

## 8. AUTO-SYNC MECHANISM

### On-Demand Sync (User Selects City)

**Trigger:** User clicks city in UI → Frontend calls GET /api/forecasts/actuelle/{villeId}

**Flow:**
```
1. Controller checks if data exists in MongoDB
2. If NO → autoSyncCity(villeId)
3. ConcurrentSyncService acquires lock (mutex per city)
4. ConfigService.getOrCreateDefault(villeId)
   - If config exists: use it
   - If not: verify city in MS1, create default config
5. SynchronisationService.forcerSynchronisation(villeId)
   - Fetch city coords from MS1
   - Call OpenMeteo API
   - Parse response
   - Save to MongoDB
   - Set status to SUCCES
6. Publish previsions.actualisees event
7. Return data to user
```

**Concurrency Control:**
- ReentrantLock per city prevents duplicate syncs
- If 10 users request same city simultaneously → only 1 sync executes
- Others wait for first sync to complete

**Idempotency:**
- Safe to call multiple times
- Uses upsert (update if exists, insert if new)
- No duplicate data in database

### Scheduled Auto-Sync (Periodic)

**Scheduler:** `AutoSyncScheduler` runs at startup + every 3 hours

**Task:**
```
1. Find all active sync configs
2. For each config:
   - Check if due (now > lastSync + frequenceHeures)
   - OR status is ECHEC (failed last time, retry)
3. Execute sync for each due city
4. Continue even if one city fails
```

**Startup Delay:** 2 seconds (let Eureka registration complete)

**Interval:** 3 hours = 180 minutes

---

## 9. CONFIGURATION

### application.properties

```properties
# Service
spring.application.name=forecast-service
server.port=8033

# MongoDB
spring.data.mongodb.uri=${MONGODB_URI:mongodb://localhost:27017/forecast_db}

# Eureka
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka}
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true
eureka.instance.lease-renewal-interval-in-seconds=10
eureka.instance.lease-expiration-duration-in-seconds=30

# RabbitMQ
spring.rabbitmq.host=${RABBITMQ_HOST:localhost}
spring.rabbitmq.port=${RABBITMQ_PORT:5672}
spring.rabbitmq.username=${RABBITMQ_USERNAME:guest}
spring.rabbitmq.password=${RABBITMQ_PASSWORD:guest}
spring.rabbitmq.listener.simple.default-requeue-rejected=false
spring.rabbitmq.listener.simple.recovery-interval=30000

# Keycloak
spring.security.oauth2.resourceserver.jwt.issuer-uri=${KEYCLOAK_ISSUER_URI:http://localhost:8080/realms/SkyCast}
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=${KEYCLOAK_JWK_SET_URI:http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs}

# Feign Timeouts
feign.client.config.default.connectTimeout=2000
feign.client.config.default.readTimeout=5000

# RabbitMQ Config
app.rabbitmq.exchange=skycast.events
app.rabbitmq.routing-key.previsions-actualisees=previsions.actualisees
app.rabbitmq.queue.location-deleted=ms3.location-deleted.queue
app.rabbitmq.queue.location-city-stored=ms3.location-city-stored.queue

# MS1 Verification
ms1.verification.enabled=true

# Demo Data
app.demo-data.enabled=true
app.demo-data.auto-sync=true

# Scheduler
app.scheduler.sync.enabled=true
```

### Environment Variables (for Docker/CI)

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

## 10. ERROR HANDLING & RESILIENCE

### On Errors

| Error | Response | Action |
|-------|----------|--------|
| City not found (non-numeric ID) | 404 Not Found | No sync attempted |
| City not in MS1 | 404 Not Found | No sync config created |
| OpenMeteo API down | 503 Service Unavailable | Mark status ECHEC, retry on next scheduler |
| MongoDB down | 503 Service Unavailable | Can't save data |
| MS1 unreachable | 503 Service Unavailable | Can't verify city |
| RabbitMQ down | 200 (warning logged) | Sync continues, event not published |
| Keycloak down | 401 Unauthorized | Admin endpoints fail, public endpoints work |

### Retry Strategy

- **Feign calls:** No automatic retry (timeout = fail)
- **RabbitMQ:** No requeue on failure (avoid infinite loops)
- **Scheduler:** Retries cities with status ECHEC on next run

---

## 11. STARTUP CHECKLIST

Before starting MS3, ensure:

- [ ] PostgreSQL running (for Keycloak)
- [ ] Keycloak running (for JWT validation)
- [ ] MongoDB running (for data storage)
- [ ] RabbitMQ running (for events)
- [ ] Eureka running (for service discovery)
- [ ] Gateway running (optional, can call MS3 directly)
- [ ] Network connectivity to all services

**Startup log indicators:**

```
✅ [DiscoveryClient] Registering application FORECAST-SERVICE with eureka
✅ [DiscoveryClient] InstanceInfoReplicator onDemandUpdate
✅ [ScheduledThreadPoolExecutor] Initializing Spring DispatcherServlet 'dispatcherServlet'
✅ [AutoSyncScheduler] Initial sync scheduled in 2 seconds
✅ Tomcat started on port(s): 8033 with context path ''
```

---

## 12. CODE STRUCTURE

```
Backend/forecast-service/
├── src/main/java/com/skycast/forecastservice/
│   ├── controller/
│   │   └── ForecastPublicController.java      # REST endpoints
│   ├── service/
│   │   ├── SynchronisationService.java        # Core sync logic
│   │   ├── ConfigurationSynchronisationService.java
│   │   ├── ConcurrentSyncService.java         # Mutex per city
│   │   ├── PrevisionHoraireService.java
│   │   ├── PrevisionQuotidienneService.java
│   │   ├── CurrentWeatherService.java
│   │   ├── VilleService.java                  # MS1 integration
│   │   └── ActivityPlanifieeService.java
│   ├── messaging/
│   │   ├── LocationCityStoredListener.java    # RabbitMQ listener
│   │   └── event/
│   │       ├── PrevisionsActualiseesEvent.java
│   │       └── LocationCityStoredEvent.java
│   ├── scheduler/
│   │   └── AutoSyncScheduler.java             # Periodic sync
│   ├── client/
│   │   ├── MS1LocationClient.java             # Feign client
│   │   └── dto/
│   ├── config/
│   │   ├── RabbitMQConfig.java
│   │   └── SecurityConfig.java
│   ├── document/
│   │   ├── PrevisionHoraire.java
│   │   ├── PrevisionQuotidienne.java
│   │   ├── CurrentWeather.java
│   │   └── ConfigurationSynchronisation.java
│   ├── repository/
│   │   ├── PrevisionHoraireRepository.java
│   │   ├── PrevisionQuotidienneRepository.java
│   │   └── ConfigurationSynchronisationRepository.java
│   ├── exception/
│   │   ├── ResourceNotFoundException.java
│   │   ├── ServiceUnavailableException.java
│   │   └── BadGatewayException.java
│   └── ForecastServiceApplication.java
├── src/main/resources/
│   └── application.properties
└── pom.xml
```

---

## 13. MAVEN BUILD

**Build:**
```bash
cd Backend/forecast-service
./mvnw clean package -DskipTests
```

**Run:**
```bash
java -jar target/forecast-service-1.0.0.jar
```

**Test:**
```bash
./mvnw test
```

---

## 14. INTEGRATION WITH OTHER SERVICES

### MS1 (Location Service)

**Called by MS3 for:**
- Verify city exists (validate villeId)
- Get city coordinates (latitude, longitude)
- Get city timezone (for local time formatting)

**Feign client:** `MS1LocationClient.getVilleById(cityId)`

**Failure tolerance:** City must exist in MS1 to create sync config

---

### MS5 (Alerts Service)

**Receives from MS3:**
- Event: `previsions.actualisees` on RabbitMQ

**Calls back to MS3 for:**
- GET `/api/forecasts/horaires/{villeId}` - fetch hourly data
- GET `/api/forecasts/actuelle/{villeId}` - fetch current data

**Contract:** See MS3 → MS5 contract in separate document

---

### Gateway (API Gateway)

**Routes to MS3:**
```
GET /api/forecasts/** → lb://forecast-service:8033/api/forecasts/**
```

**Behavior:**
- Load balances across multiple MS3 instances (if any)
- Adds CORS headers
- Dedupes response headers

---

## 15. TESTING

### Unit Tests

```bash
mvn test -Dtest=ForecastPublicControllerTest
mvn test -Dtest=SynchronisationServiceTest
```

### Manual Testing

**Check if MS3 is up:**
```bash
curl http://localhost:8033/actuator/health
```

**Test current weather endpoint:**
```bash
curl http://localhost:8033/api/forecasts/actuelle/8
```

**Test auto-sync (should fetch from OpenMeteo):**
```bash
curl http://localhost:8085/api/forecasts/horaires/8
```

**Force sync via admin:**
```bash
curl -X POST http://localhost:8033/api/admin/sync/8 \
  -H "Authorization: Bearer <jwt_token>"
```

---

## 16. TROUBLESHOOTING

| Issue | Cause | Solution |
|-------|-------|----------|
| Port 8033 already in use | Another service on port | Kill process or change port |
| Eureka registration fails | Eureka not running or wrong URL | Start Eureka, check URL |
| MongoDB connection fails | MongoDB not running | Start MongoDB on port 27017 |
| No data returned (503) | OpenMeteo API down | Check internet, check OpenMeteo status |
| RabbitMQ connection fails | RabbitMQ not running | Start RabbitMQ on port 5672 |
| JWT validation fails (401) | Keycloak token invalid/expired | Re-login, get new token |
| Duplicate syncs happening | Concurrency issue | Check for multiple threads, increase lock timeout |

---

## 17. BRANCH & COMMITS

**Branch Name:** `ilef`

**Latest Commit:**
```
aa30094 TASK 8: Implement On-Demand Auto-Sync for Forecasts - Frontend now calls real MS3 API

- Updated weather-card to call ForecastApi.getCurrentWeather() instead of demo data
- Added support for all 8 weather condition types
- Frontend gracefully falls back to demo data if API unavailable
- Verified all three forecast endpoints working
- Gateway correctly routes requests to MS3:8033
- Auto-sync triggers on-demand when user selects city without cached data
```

**To pull:**
```bash
git fetch origin ilef:ilef
git checkout ilef
```

---

## 18. CONTACTS & SUPPORT

**Primary Contact:** Ilef  
**Branch:** `ilef`  
**Questions:** Ask in team chat or comment on PRs

---

## 19. CHANGELOG

### v1.0.0 (2026-12-27) ✅ Production Ready

**Features:**
- ✅ On-demand auto-sync when user selects city
- ✅ Concurrent sync with mutex (no duplicates)
- ✅ Scheduled auto-refresh (every 3 hours)
- ✅ City listener for new cities from MS1
- ✅ RabbitMQ event publishing to MS5
- ✅ Public REST API for weather data
- ✅ Admin API for sync management
- ✅ JWT authentication on admin endpoints
- ✅ Graceful error handling
- ✅ OpenMeteo integration

**Known Issues:**
- None

**Breaking Changes:**
- None

---

## 20. SIGNATURE

```
MS3 Forecast Service Contract v1.0.0
Authored by: Ilef
Reviewed by: Team
Date: 2026-12-27

Branch: ilef
Status: ✅ READY FOR PRODUCTION

All team members pulling this service must:
1. Read this contract completely
2. Ensure all dependencies are running
3. Test locally before deployment
4. Report any issues immediately
5. Follow the error handling guidelines
6. Never modify port 8033 without team agreement
```

---

**End of Contract**
