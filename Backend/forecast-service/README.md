# MS3 Forecast Service - Complete Documentation

**Production-ready weather forecast microservice for SkyCast platform.**

> **Branch:** `ilef` | **Status:** ✅ Ready | **Port:** 8033

---

## Overview

MS3 (Forecast Service) is a Spring Boot microservice that:
- **Fetches** real-time weather data from OpenMeteo API
- **Stores** forecasts in MongoDB (hourly, daily, current)
- **Publishes** events when forecasts update (for alerts system)
- **Auto-syncs** on-demand when users select cities
- **Refreshes** periodically (every 3 hours) for stale data
- **Integrates** with MS1 (Location), MS5 (Alerts), and Gateway

---

## Quick Links

📖 **For teammates pulling this code:**
- **[QUICK_START.md](QUICK_START.md)** - Get running in 5 minutes
- **[MS3_CONTRACT.md](MS3_CONTRACT.md)** - Complete service contract
- **[COMMUNICATION_PATTERNS.md](COMMUNICATION_PATTERNS.md)** - How MS3 talks to other services

---

## Architecture at a Glance

```
┌─── FRONTEND (port 4200) ───────────┐
│  User clicks city                  │
│  ↓                                 │
│  GET /api/forecasts/actuelle/{id}  │
└──────────┬────────────────────────┘
           │
           ↓
┌─── GATEWAY (port 8085) ────────────┐
│  Routes to: lb://forecast-service  │
└──────────┬────────────────────────┘
           │
           ↓
┌─── MS3 (port 8033) ─────────────────────────────┐
│                                                  │
│  1. Check MongoDB for existing data             │
│     If NO data → Auto-sync triggered            │
│                                                  │
│  2. Lock per city (prevent duplicate syncs)     │
│                                                  │
│  3. Create sync config (if missing)             │
│     → Calls MS1 to verify city exists           │
│     → Gets city coordinates & timezone          │
│                                                  │
│  4. Call OpenMeteo API                          │
│     → Fetch hourly & daily forecasts            │
│                                                  │
│  5. Parse & save to MongoDB                     │
│     → upsert (no duplicates)                    │
│                                                  │
│  6. Publish event: previsions.actualisees       │
│     → RabbitMQ → MS5 (Alerts) consumes event    │
│                                                  │
│  7. Return data to user                         │
│                                                  │
└──────────┬────────────────────────────────────┘
           │
           ↓
┌─── RESPONSE ───────────────────────┐
│ { temperature, humidity, wind,     │
│   condition, observedAt }          │
│                                    │
│ User sees: "9.6°C Ensoleillé ☀"   │
└────────────────────────────────────┘
```

---

## Key Features

| Feature | Details |
|---------|---------|
| **On-Demand Sync** | Auto-fetch when user selects city with no data |
| **Concurrency Control** | Mutex per city prevents duplicate API calls |
| **Periodic Refresh** | Scheduler syncs every 3 hours for active cities |
| **City Listener** | Auto-creates sync configs for new cities from MS1 |
| **Event Publishing** | Publishes `previsions.actualisees` to MS5 (Alerts) |
| **REST API** | Public endpoints for weather data (3 endpoints) |
| **Admin API** | Secure endpoints for forcing sync & managing configs |
| **Error Handling** | Graceful degradation - never crashes |
| **Idempotency** | Safe to call sync multiple times |
| **Service Discovery** | Eureka registration, Feign clients, Gateway routing |

---

## REST API Endpoints

### Public (No Authentication)

```bash
# Get current weather
GET /api/forecasts/actuelle/{villeId}
→ Returns: temperature, humidity, wind, condition, observedAt

# Get hourly forecasts (24-168 hours)
GET /api/forecasts/horaires/{villeId}
→ Returns: Array of [dateHeure, temperature, probabilitePluie, condition]

# Get daily forecasts (7+ days)
GET /api/forecasts/quotidiennes/{villeId}
→ Returns: Array of [date, temperatureMin, temperatureMax, condition]
```

### Admin (JWT + admin role required)

```bash
# Force synchronization
POST /api/admin/sync/{villeId}
→ Triggers immediate sync, returns 204

# List all sync configurations
GET /api/admin/sync-configs
→ Returns: Array of ConfigurationSynchronisation objects

# Update sync configuration
PUT /api/admin/sync-configs/{id}
→ Update frequency, days, active status
```

---

## Technology Stack

| Component | Version | Purpose |
|-----------|---------|---------|
| **Spring Boot** | 3.x | Framework |
| **MongoDB** | 5+ | Forecast data store |
| **RabbitMQ** | 4.x | Event broker |
| **Eureka** | Spring Cloud | Service discovery |
| **Feign** | Spring Cloud | Service-to-service calls |
| **Keycloak** | 26.8 | Authentication/JWT |
| **OpenMeteo API** | Public | Weather data source |

---

## Startup Requirements

Before starting MS3, ensure these services are running:

| Service | Port | Purpose | Critical? |
|---------|------|---------|-----------|
| PostgreSQL | 5432 | Keycloak database | ✅ Yes |
| Keycloak | 8080 | JWT validation | ✅ Yes |
| MongoDB | 27017 | Forecast data | ✅ Yes |
| RabbitMQ | 5672 | Event broker | ⚠️ Optional* |
| Eureka | 8761 | Service discovery | ✅ Yes |
| MS1 | 8081 | City verification | ✅ Yes |

*RabbitMQ: Optional for local testing, critical for production (MS5 integration)

---

## Configuration

**Main properties file:** `src/main/resources/application.properties`

**Key settings:**
```properties
server.port=8033                              # Fixed port
eureka.client.service-url.defaultZone=...     # Eureka URL
spring.data.mongodb.uri=...                   # MongoDB URI
spring.rabbitmq.host=...                      # RabbitMQ host
app.scheduler.sync.enabled=true                # Enable periodic sync
feign.client.config.default.connectTimeout=2000
feign.client.config.default.readTimeout=5000
```

**Environment variables (for Docker/CI):**
```bash
MONGODB_URI              # e.g., mongodb://mongo:27017/forecast_db
EUREKA_URL               # e.g., http://eureka:8761/eureka
RABBITMQ_HOST            # e.g., rabbitmq
RABBITMQ_PORT            # e.g., 5672
KEYCLOAK_ISSUER_URI      # e.g., http://keycloak:8080/realms/SkyCast
KEYCLOAK_JWK_SET_URI     # e.g., http://keycloak:8080/realms/SkyCast/protocol/openid-connect/certs
```

---

## Running MS3

### From IDE
```bash
# In IntelliJ/Eclipse:
1. Right-click ForecastServiceApplication.java
2. Run 'ForecastServiceApplication'
```

### From Command Line
```bash
# Build
./mvnw clean package -DskipTests

# Run JAR
java -jar target/forecast-service-1.0.0.jar

# With environment variables
export MONGODB_URI=mongodb://localhost:27017/forecast_db
export EUREKA_URL=http://localhost:8761/eureka
java -jar target/forecast-service-1.0.0.jar
```

### Verify Running
```bash
# Health check
curl http://localhost:8033/actuator/health

# Test API
curl http://localhost:8033/api/forecasts/actuelle/8

# Check Eureka registration
curl http://localhost:8761 | grep forecast-service
```

---

## Integration Points

### Sends To

| Service | Protocol | Message | When |
|---------|----------|---------|------|
| **MS5 (Alerts)** | RabbitMQ | `previsions.actualisees` | After successful sync |
| **MS1 (Location)** | Feign/REST | `GET /api/villes/{id}` | When verifying city |
| **OpenMeteo** | HTTP REST | Weather query | During sync |
| **MongoDB** | Native | CRUD operations | Storing forecasts |

### Receives From

| Service | Protocol | Message | Action |
|---------|----------|---------|--------|
| **Frontend** | HTTP/Gateway | `GET /api/forecasts/**` | Return weather data |
| **Gateway** | HTTP | Routed requests | Forward to handlers |
| **MS1** | RabbitMQ | `location.city.stored` | Create sync config |
| **Eureka** | HTTP | Service registry | Register/discover services |

---

## Common Tasks

### Force Sync for a City
```bash
curl -X POST http://localhost:8033/api/admin/sync/8 \
  -H "Authorization: Bearer <jwt_token>"
```

### View Sync Configurations
```bash
curl http://localhost:8033/api/admin/sync-configs \
  -H "Authorization: Bearer <jwt_token>" | jq
```

### Check MongoDB Data
```bash
mongosh localhost:27017/forecast_db

> db.prevision_horaires.find({ villeId: "8" }).limit(5)
> db.prevision_quotidiennes.find({ villeId: "8" })
> db.current_weather.find({ villeId: "8" })
> db.configuration_synchronisations.find()
```

### Check RabbitMQ Events
```bash
# Web UI: http://localhost:15672 (guest/guest)
# Navigate to: Exchanges → skycast.events
#              Queues → ms5.previsions-actualisees.queue
```

---

## Testing

### Unit Tests
```bash
./mvnw test

# Specific test
./mvnw test -Dtest=ForecastPublicControllerTest
```

### Manual API Testing

**Current weather:**
```bash
curl http://localhost:8033/api/forecasts/actuelle/8 | jq
# Should return temperature, humidity, wind, condition
```

**Hourly forecasts:**
```bash
curl http://localhost:8033/api/forecasts/horaires/8 | jq '.[] | {dateHeure, temperature, condition}'
# Should return 24+ hourly records
```

**Daily forecasts:**
```bash
curl http://localhost:8033/api/forecasts/quotidiennes/8 | jq '.[] | {date, temperatureMin, temperatureMax}'
# Should return 7+ daily records
```

---

## Troubleshooting

| Problem | Cause | Solution |
|---------|-------|----------|
| Port 8033 in use | Another service | Kill process or use different port |
| Eureka registration fails | Eureka not running | Start Eureka on port 8761 |
| MongoDB connection refused | MongoDB not running | Start MongoDB on port 27017 |
| No forecast data (503) | OpenMeteo down | Check internet, check https://api.open-meteo.com |
| RabbitMQ connection fails | RabbitMQ not running | Start RabbitMQ, or comment out rabbitmq config |
| JWT validation fails (401) | Invalid token | Re-authenticate, get new token |
| Duplicate syncs happening | Race condition | Check for concurrent requests, verify lock |

---

## Documentation

| Document | Purpose |
|----------|---------|
| **[QUICK_START.md](QUICK_START.md)** | 5-minute setup guide for teammates |
| **[MS3_CONTRACT.md](MS3_CONTRACT.md)** | Complete service contract (20 sections) |
| **[COMMUNICATION_PATTERNS.md](COMMUNICATION_PATTERNS.md)** | How MS3 communicates (8 sections) |
| **[README.md](README.md)** | This file - overview & reference |

---

## Code Structure

```
Backend/forecast-service/
├── src/main/java/com/skycast/forecastservice/
│   ├── ForecastServiceApplication.java       # Main class
│   ├── controller/
│   │   └── ForecastPublicController.java     # REST endpoints
│   ├── service/
│   │   ├── SynchronisationService.java       # Core sync logic
│   │   ├── ConcurrentSyncService.java        # Mutex per city
│   │   ├── ConfigurationSynchronisationService.java
│   │   ├── PrevisionHoraireService.java
│   │   ├── PrevisionQuotidienneService.java
│   │   ├── CurrentWeatherService.java
│   │   ├── VilleService.java                 # MS1 integration
│   │   └── ActivityPlanifieeService.java
│   ├── messaging/
│   │   ├── LocationCityStoredListener.java   # RabbitMQ listener
│   │   └── event/
│   │       ├── PrevisionsActualiseesEvent.java
│   │       └── LocationCityStoredEvent.java
│   ├── scheduler/
│   │   └── AutoSyncScheduler.java            # Periodic sync
│   ├── client/
│   │   ├── MS1LocationClient.java            # Feign to MS1
│   │   └── dto/
│   │       └── VilleDto.java
│   ├── config/
│   │   ├── RabbitMQConfig.java
│   │   ├── SecurityConfig.java
│   │   └── FeignConfig.java
│   ├── document/                             # MongoDB documents
│   │   ├── PrevisionHoraire.java
│   │   ├── PrevisionQuotidienne.java
│   │   ├── CurrentWeather.java
│   │   └── ConfigurationSynchronisation.java
│   ├── repository/
│   │   ├── PrevisionHoraireRepository.java
│   │   ├── PrevisionQuotidienneRepository.java
│   │   └── ConfigurationSynchronisationRepository.java
│   ├── dto/
│   │   ├── request/
│   │   └── response/
│   └── exception/
│       ├── ResourceNotFoundException.java
│       ├── ServiceUnavailableException.java
│       └── BadGatewayException.java
├── src/main/resources/
│   ├── application.properties
│   └── application-local.properties
├── src/test/java/...
├── pom.xml
├── MS3_CONTRACT.md                           # Service contract
├── QUICK_START.md                            # Setup guide
├── COMMUNICATION_PATTERNS.md                 # Integration guide
└── README.md                                 # This file
```

---

## Performance Characteristics

| Metric | Value | Notes |
|--------|-------|-------|
| **Sync Time** | 1-2 seconds | From API call to database save |
| **Concurrent Syncs** | Unlimited | But only 1 per city (mutex) |
| **Data Freshness** | ≤ 3 hours | Periodic refresh interval |
| **API Response Time** | < 100ms | From cache (MongoDB) |
| **Initial Forecast Load** | 1-3 seconds | Auto-sync triggered |
| **RabbitMQ Latency** | < 100ms | Event published immediately |

---

## Security

- **Public endpoints:** No authentication required
- **Admin endpoints:** JWT token + `admin` role required
- **Database:** MongoDB accessed locally only
- **Feign clients:** Credentials in application.properties (not passed in requests)
- **Keycloak:** JWT signature validated against JWK public key

**To test admin endpoints:**
```bash
# Get JWT token (from Keycloak)
# Then use in header:
curl -X GET http://localhost:8033/api/admin/sync-configs \
  -H "Authorization: Bearer eyJhbGciOiJSUzI1NiIs..."
```

---

## Deployment

### Docker Compose
```yaml
version: '3.8'
services:
  forecast-service:
    image: openjdk:17-slim
    ports:
      - "8033:8033"
    environment:
      MONGODB_URI: mongodb://mongo:27017/forecast_db
      EUREKA_URL: http://eureka:8761/eureka
      RABBITMQ_HOST: rabbitmq
    depends_on:
      - mongo
      - rabbitmq
      - eureka
```

### Kubernetes (future)
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: forecast-service
spec:
  replicas: 2  # Multiple instances, load balanced
  ports:
    - containerPort: 8033
  env:
    - name: EUREKA_URL
      value: http://eureka:8761/eureka
```

---

## Support & Questions

**Primary Contact:** Ilef  
**Branch:** `ilef`  
**Team Chat:** Ask in #forecasts or @Ilef

---

## Changelog

### v1.0.0 (2026-12-27) ✅
- ✅ On-demand auto-sync
- ✅ Concurrent sync (mutex)
- ✅ Scheduled auto-refresh
- ✅ City listener (MS1)
- ✅ RabbitMQ events (to MS5)
- ✅ Public REST API
- ✅ Admin API (JWT protected)
- ✅ OpenMeteo integration
- ✅ Graceful error handling

### v0.9.0 (2026-12-20)
- Backend structure & repositories
- MongoDB document models
- Initial Feign client setup

---

## License & Usage

**Code Status:** Production Ready  
**Branch:** `ilef`  
**Team:** SkyCast Development

**Before using:**
1. Read [QUICK_START.md](QUICK_START.md)
2. Ensure dependencies running
3. Build & test locally
4. Report issues to Ilef

---

**Last Updated:** 2026-12-27  
**Version:** 1.0.0  
**Status:** ✅ Ready for Production
