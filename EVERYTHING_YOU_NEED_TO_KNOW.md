# Everything You Need to Know About Your SkyCast Architecture

**Complete guide to all communication mechanisms, architectures, and team contracts.**

---

## 📚 Table of Contents

1. **Communication Types** - Sync vs Async
2. **Service Interactions** - How MSs talk
3. **Infrastructure** - Eureka, Gateway, Keycloak, Docker
4. **RabbitMQ Events** - All event flows
5. **Data Persistence** - MongoDB & PostgreSQL
6. **Security** - Authentication & Authorization
7. **Your MS3 Contract** - For teammates
8. **Troubleshooting** - Common issues
9. **Deployment** - Local to Production

---

## 1️⃣ COMMUNICATION TYPES

### A. SYNCHRONOUS (Request-Response)

**Definition:** Service A calls Service B, waits for response, processes it.

**Mechanism: Feign Clients (HTTP via Eureka)**

```
MS3 → Feign → Eureka (lookup) → MS1 → Response
```

**Example: MS3 calls MS1 to verify city**
```java
@FeignClient(name = "location-service")
public interface MS1LocationClient {
    @GetMapping("/api/villes/{id}")
    VilleDto getVilleById(@PathVariable Long id);
}

// Usage
VilleDto ville = ms1Client.getVilleById(8);
// Returns: { id: 8, name: Nabeul, lat: 35.9, lon: 10.76, tz: Africa/Tunis }
```

**Flow:**
```
MS3 (8033)
  ↓ Feign interceptor
Eureka (8761) - lookup "location-service"
  ↓ 
MS1 (8081) - found!
  ↓ HTTP GET /api/villes/8
  ↓ 
Response: { coordinates, timezone }
  ↓
MS3 uses data to sync forecasts
```

**Characteristics:**
- ✅ Immediate response
- ✅ Strong coupling (must know service name)
- ✅ Automatic Eureka discovery
- ✅ Timeouts (2s connect, 5s read)
- ❌ Cascading failures (if MS1 down, MS3 fails)

**Error Handling:**
- 404 Not Found → City doesn't exist
- 503 Service Unavailable → MS1 down
- Timeout → No response
- **Action:** Catch exception, return error to user

### B. ASYNCHRONOUS (Event-Driven)

**Definition:** Service A publishes event, multiple services may listen (decoupled).

**Mechanism: RabbitMQ (Message Broker)**

```
MS3 → RabbitMQ → (queued) → MS5 receives
```

**Example: MS3 publishes forecast update event**
```java
// MS3 publishes after sync
rabbitTemplate.convertAndSend(
    "skycast.events",           // Exchange
    "previsions.actualisees",   // Routing key
    PrevisionsActualiseesEvent  // Message
);

// MS5 listens
@RabbitListener(queues = "ms5.previsions-actualisees.queue")
public void onPrevisionsActualisees(PrevisionsActualiseesEvent event) {
    // Create alert if threshold exceeded
}
```

**Flow:**
```
MS3 (8033)
  ↓ Publish to RabbitMQ
RabbitMQ (5672) - broker
  ↓ Topic Exchange: skycast.events
  ↓ Routing key: previsions.actualisees
  ↓ (message persisted in queue)
MS5 (8086) - consumer listens
  ↓ Message delivered
  ↓ Process event
  ↓ Calls MS3 REST to get hourly data
  ↓ Creates alert
  ↓ Publishes alert.created event
```

**Characteristics:**
- ✅ Loose coupling (services don't know each other)
- ✅ Async processing (non-blocking)
- ✅ Reliable (message persisted until consumed)
- ✅ Scalable (multiple consumers)
- ❌ Eventual consistency (delay between publish & consume)

**Reliability:**
- If MS5 not running: message queued, delivered later
- If MS5 crashes: RabbitMQ keeps message
- If duplicate event: MS5 must handle (idempotency)

---

## 2️⃣ SERVICE INTERACTIONS

### Your 7 Microservices

| MS | Port | Purpose | Talks To |
|----|------|---------|----------|
| **MS1** | 8081 | Locations (cities) | - |
| **MS2** | 8082 | Forecast alerts | - |
| **MS3** | 8033 | Forecasts (**YOUR MS**) | MS1, OpenMeteo |
| **MS4** | 8084 | Preferences (favorites) | MS1 |
| **MS5** | 8086 | Alert management | MS3, MS4 |
| **MS6** | 8087 | (Future) | - |
| **Gateway** | 8085 | API Gateway | All MSs |

### Your MS3 Interactions

**MS3 calls OUT to:**
```
MS1 (Feign/HTTP)
  ├─ GET /api/villes/{id} - Verify city exists
  ├─ GET coordinates & timezone - For OpenMeteo
  
OpenMeteo API (HTTP)
  ├─ GET /v1/forecast - Fetch weather data
  
MongoDB (native)
  ├─ Save/update forecasts
  ├─ Save sync configurations
```

**MS3 receives FROM:**
```
Frontend (HTTP via Gateway)
  ├─ GET /api/forecasts/actuelle/{villeId}
  ├─ GET /api/forecasts/horaires/{villeId}
  ├─ GET /api/forecasts/quotidiennes/{villeId}
  
MS1 (RabbitMQ event)
  ├─ location.city.stored - New city created
  
Admin (HTTP)
  ├─ POST /api/admin/sync/{villeId} - Force sync
  ├─ GET /api/admin/sync-configs - List configs
```

**MS3 publishes TO:**
```
MS5 (RabbitMQ event)
  ├─ previsions.actualisees - After successful sync
  
(Future) MS7 (RabbitMQ event)
  ├─ activity.verdict.updated - Activity recommendations
```

---

## 3️⃣ INFRASTRUCTURE

### A. EUREKA SERVICE REGISTRY (port 8761)

**Purpose:** Central service discovery

**How it works:**
```
1. MS3 starts up
   ↓
2. Sends registration to Eureka
   "I'm forecast-service at http://169.254.144.233:8033"
   
3. Eureka stores registration
   
4. Other services look up "forecast-service"
   ↓ Eureka returns: http://169.254.144.233:8033
   
5. Feign client connects to that URL
```

**UI:** `http://localhost:8761`
- Shows all registered services
- Shows health status (UP/DOWN)
- Shows instance count

**Key config:**
```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka
eureka.instance.lease-renewal-interval-in-seconds=10  # Heartbeat
eureka.instance.lease-expiration-duration-in-seconds=30 # Remove if silent
```

### B. GATEWAY (port 8085)

**Purpose:** Single entry point for frontend, routes to MSs

**How it works:**
```
Frontend: GET http://localhost:8085/api/forecasts/actuelle/8
  ↓
Gateway: Matches route /api/forecasts/**
  ↓
Gateway: Looks up "forecast-service" in Eureka
  ↓ Found: http://169.254.144.233:8033
  ↓
Gateway: Forwards request
  GET http://169.254.144.233:8033/api/forecasts/actuelle/8
  ↓
MS3 responds with weather data
  ↓
Gateway returns to frontend
```

**Configuration:**
```yaml
routes:
  - id: FORECAST-FORECASTS
    uri: lb://forecast-service  # Load-balanced
    predicates:
      - Path=/api/forecasts/**
```

**Benefits:**
- Single entry point (IP/port)
- Load balancing (if multiple MS3 instances)
- CORS headers
- Circuit breaking (future)

### C. KEYCLOAK (port 8080) - Authentication

**Purpose:** User login & JWT token generation

**How it works:**

**User Login:**
```
1. User clicks "Login"
   ↓
2. Frontend redirects to Keycloak:
   http://localhost:8080/realms/SkyCast/protocol/openid-connect/auth
   ?client_id=skycast-frontend
   &redirect_uri=http://localhost:4200/auth/callback
   
3. User enters credentials in Keycloak
   
4. Keycloak validates credentials
   
5. Keycloak redirects to frontend with auth code:
   http://localhost:4200/auth/callback?code=xyz
   
6. Frontend exchanges code for JWT token
   
7. Frontend stores JWT in localStorage
   
8. Frontend sends JWT in all API requests:
   Authorization: Bearer eyJhbGciOiJSUzI1NiIs...
```

**JWT Structure (decoded):**
```json
{
  "iss": "http://localhost:8080/realms/SkyCast",
  "sub": "user-id-uuid",
  "preferred_username": "amira",
  "email": "amira@example.com",
  "realm_access": {
    "roles": ["user", "admin"]
  },
  "exp": 1234567890  // Expiration
}
```

**Backend Validation:**
```
1. Frontend sends JWT
   Authorization: Bearer eyJ...
   
2. Spring Security intercepts request
   
3. Extracts JWT token
   
4. Fetches JWK (public key) from Keycloak
   
5. Validates JWT signature
   
6. Checks expiration (is token still valid?)
   
7. Checks roles (does user have @PreAuthorize role?)
   
8. If valid: allow request
   If invalid: return 401 Unauthorized
```

**Realm:** `SkyCast`
**Clients:**
- `skycast-frontend` - For browser login
- `skycast-backend` - For server-to-server

---

### D. DOCKER & CONTAINERIZATION

**Current Setup:** Services run on Windows (mostly)

**Docker Benefits:**
- Isolation
- Reproducibility
- Scaling (run multiple instances)
- Environment consistency

**Services that could run in Docker:**
```
- Eureka (port 8761)
- RabbitMQ (port 5672)
- MongoDB (port 27017)
- Keycloak (port 8080)
- PostgreSQL (port 5432)
- MS1, MS2, MS3, MS4, MS5 (various ports)
- Gateway (port 8085)
```

**Docker Compose Example:**
```yaml
version: '3.8'
services:
  eureka:
    image: openjdk:17-slim
    ports: ["8761:8761"]
    
  rabbitmq:
    image: rabbitmq:4-management
    ports: ["5672:5672", "15672:15672"]
    
  mongodb:
    image: mongo:latest
    ports: ["27017:27017"]
    
  forecast-service:
    build: ./Backend/forecast-service
    ports: ["8033:8033"]
    environment:
      EUREKA_URL: http://eureka:8761/eureka
      MONGODB_URI: mongodb://mongodb:27017/forecast_db
      RABBITMQ_HOST: rabbitmq
    depends_on:
      - eureka
      - rabbitmq
      - mongodb
```

---

## 4️⃣ RABBITMQ EVENTS

### Team Event Flow

**All events use common exchange:** `skycast.events` (topic type)

#### Event 1: location.city.stored (MS1 → MS3, MS4)

**When:** New city created in MS1

**Message:**
```json
{
  "cityId": 9,
  "name": "Djerba",
  "latitude": 33.8,
  "longitude": 10.76,
  "timezone": "Africa/Tunis"
}
```

**MS3 Action:**
```java
@RabbitListener(queues = "ms3.location-city-stored.queue")
public void onCityStored(LocationCityStoredEvent event) {
    // Auto-create sync config
    configService.getOrCreateDefault(String.valueOf(event.getCityId()));
}
```

**Result:** New city automatically queued for sync

#### Event 2: previsions.actualisees (MS3 → MS5)

**When:** After successful forecast synchronization

**Message:**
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

**MS5 Action:**
```java
@RabbitListener(queues = "ms5.previsions-actualisees.queue")
public void onPrevisionsActualisees(PrevisionsActualiseesEvent event) {
    // Fetch hourly data from MS3 REST API
    List<PrevisionHoraire> horaires = forecastClient.horaires(event.villeId());
    
    // Apply thresholds
    if (horaires.stream().anyMatch(h -> h.temperature < THRESHOLD)) {
        // Create alert
    }
}
```

**Result:** Alerts created based on forecast thresholds

#### Event 3: location.deleted (MS1 → MS3)

**When:** City deleted in MS1

**Action:** MS3 removes sync config for that city

#### Event 4: alert.created (MS5 → MS4)

**When:** New alert created

**Action:** MS4 may update user favorites or disable activities

---

## 5️⃣ DATA PERSISTENCE

### A. MongoDB (MS3 Data)

**Database:** `forecast_db`

**Collections:**

**1. prevision_horaires**
```json
{
  "_id": ObjectId,
  "villeId": "8",
  "dateHeure": ISODate("2026-12-27T10:00:00"),
  "temperature": 9.6,
  "probabilitePluie": 42,
  "condition": "ENSOLEILLE",
  "source": "OPEN_METEO",
  "modifieLe": ISODate("2026-12-27T03:04:48Z")
}
```

**2. prevision_quotidiennes**
```json
{
  "_id": ObjectId,
  "villeId": "8",
  "date": LocalDate("2026-12-27"),
  "temperatureMin": 8.2,
  "temperatureMax": 15.3,
  "condition": "ENSOLEILLE",
  "source": "OPEN_METEO",
  "modifieLe": ISODate("2026-12-27T03:04:48Z")
}
```

**3. current_weather**
```json
{
  "_id": ObjectId,
  "villeId": "8",
  "temperature": 9.6,
  "relativeHumidity": 87,
  "windSpeed": 7.9,
  "weatherCode": 0,
  "condition": "ENSOLEILLE",
  "observationTime": ISODate("2026-12-27T04:00:00Z"),
  "cachedAt": ISODate("2026-12-27T03:04:48.973851Z")
}
```

**4. configuration_synchronisations**
```json
{
  "_id": ObjectId,
  "villeId": "8",
  "active": true,
  "frequenceHeures": 3,
  "joursPrevision": 7,
  "derniereSynchro": ISODate("2026-12-27T03:04:48Z"),
  "statutDerniereSynchro": "SUCCES",
  "modifiePar": "system-auto"
}
```

### B. PostgreSQL (Other MS Data)

**Multiple databases:**

**keycloak_db** (Keycloak)
- Realms, users, roles, clients

**location_db** (MS1)
- Cities, locations, coordinates

**preferences_db** (MS4)
- User favorites, preferences

---

## 6️⃣ SECURITY

### A. Authentication (Keycloak)

**Protected Endpoints:**
```
GET /api/admin/sync-configs (requires JWT)
POST /api/admin/sync/{villeId} (requires JWT + admin role)
```

**How to test:**
```bash
# 1. Get JWT from Keycloak (login via UI or API)
# 2. Use JWT in request
curl http://localhost:8033/api/admin/sync-configs \
  -H "Authorization: Bearer eyJhbGciOiJSUzI1NiIs..."
```

### B. Authorization (Role-Based)

**Roles:**
- `user` - Regular user, can access public endpoints
- `admin` - Can force sync, manage configs

**Spring Security annotations:**
```java
@PreAuthorize("hasRole('admin')")
public void forcerSync(@PathVariable String villeId) {
    // Only admins can call this
}
```

### C. Public Endpoints

No authentication needed:
- `GET /api/forecasts/actuelle/{villeId}`
- `GET /api/forecasts/horaires/{villeId}`
- `GET /api/forecasts/quotidiennes/{villeId}`

Anyone can check weather!

---

## 7️⃣ YOUR MS3 CONTRACT FOR TEAMMATES

**Everything they need to know:**

### Startup Checklist
```
✅ PostgreSQL (5432)
✅ Keycloak (8080)
✅ MongoDB (27017)
✅ RabbitMQ (5672)
✅ Eureka (8761)
```

### Quick Commands
```bash
# Clone
git fetch origin ilef:ilef
git checkout ilef

# Build
cd Backend/forecast-service
./mvnw clean package -DskipTests

# Run
java -jar target/forecast-service-1.0.0.jar

# Verify
curl http://localhost:8033/actuator/health
```

### REST API (3 Endpoints)
```
GET /api/forecasts/actuelle/{villeId}       → Current
GET /api/forecasts/horaires/{villeId}       → Hourly
GET /api/forecasts/quotidiennes/{villeId}   → Daily
```

### RabbitMQ Events
```
Consumes: location.city.stored
Publishes: previsions.actualisees
```

### Error Handling
```
200 OK            → Success
503 Unavailable   → Sync failed
404 Not Found     → City doesn't exist
```

### Documentation
```
START: FOR_TEAMMATES.md
THEN: MS3_CONTRACT.md
THEN: COMMUNICATION_PATTERNS.md
```

---

## 8️⃣ TROUBLESHOOTING

### Common Issues

**Port already in use**
```bash
# Find process on port 8033
netstat -ano | findstr :8033

# Kill process
taskkill /PID <pid> /F
```

**Service not registered in Eureka**
```
Check: Eureka dashboard http://localhost:8761
Wait: 10-30 seconds for registration
Check logs: "Registering application FORECAST-SERVICE"
```

**No data returned (503)**
```
Check: MongoDB running on 27017
Check: OpenMeteo API reachable
Check: MS1 running (city verification)
Check: MS3 logs for sync errors
```

**RabbitMQ connection fails**
```
Check: RabbitMQ running on 5672
Check: Credentials correct (guest/guest)
UI: http://localhost:15672
```

**JWT validation fails (401)**
```
Check: Token not expired
Check: Token has correct role (admin)
Check: Keycloak running on 8080
```

---

## 9️⃣ DEPLOYMENT

### Local Development
```bash
./mvnw spring-boot:run
```

### Docker
```bash
# Build image
docker build -t ms3:1.0 .

# Run container
docker run -p 8033:8033 \
  -e MONGODB_URI=mongodb://mongo:27017/forecast_db \
  -e EUREKA_URL=http://eureka:8761/eureka \
  ms3:1.0
```

### Production Configuration
```properties
# Use environment variables
server.port=${SERVER_PORT:8033}
spring.data.mongodb.uri=${MONGODB_URI}
eureka.client.service-url.defaultZone=${EUREKA_URL}
spring.rabbitmq.host=${RABBITMQ_HOST}
spring.rabbitmq.port=${RABBITMQ_PORT}
```

---

## 🎯 QUICK REFERENCE TABLE

| Component | Port | Protocol | Purpose |
|-----------|------|----------|---------|
| **Frontend** | 4200 | HTTP | Angular app |
| **Gateway** | 8085 | HTTP | API gateway |
| **MS3** | 8033 | HTTP | Forecasts |
| **MS1** | 8081 | HTTP | Locations |
| **Eureka** | 8761 | HTTP | Discovery |
| **RabbitMQ** | 5672 | AMQP | Events |
| **RabbitMQ UI** | 15672 | HTTP | Admin |
| **MongoDB** | 27017 | BSON | Forecast DB |
| **PostgreSQL** | 5432 | TCP | MS data |
| **Keycloak** | 8080 | HTTP | Auth |

---

## 📌 KEY PRINCIPLES

**Your team needs to understand:**

1. **Everything is discoverable** via Eureka
   - Services find each other automatically
   - No hardcoded IPs/ports

2. **Async is loosely coupled** via RabbitMQ
   - Publishers don't know consumers
   - Consumers queue messages

3. **Sync is tightly coupled** via Feign
   - Direct service-to-service calls
   - Requires both services running

4. **Gateway is the entry point** for frontend
   - Routes to MSs via Eureka
   - Load balances requests

5. **Security is centralized** in Keycloak
   - Single JWT validator
   - Role-based access control

6. **Data is isolated** per service
   - Each MS has own database
   - No shared databases

7. **Error handling is graceful**
   - Services don't crash
   - Return appropriate HTTP status
   - Log errors for debugging

---

**You now understand your entire SkyCast architecture!**

**Next: Share MS3_DELIVERY_PACKAGE.md with your team**
