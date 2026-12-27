# MS3 Communication Patterns Reference

**Quick reference for how MS3 talks to other services and receives data.**

---

## 1. SYNCHRONOUS (Request-Response) COMMUNICATION

### MS3 → MS1 (Feign Client)

**When:** 
- Verifying city exists (during auto-sync)
- Getting city coordinates for OpenMeteo call
- Validating villeId is numeric and exists

**Code:**
```java
@FeignClient(name = "location-service")
public interface MS1LocationClient {
    @GetMapping("/api/villes/{id}")
    VilleDto getVilleById(@PathVariable Long id);
}

// Usage in VilleService
public VilleDto getVille(String villeId) {
    return ms1Client.getVilleById(Long.parseLong(villeId));
}
```

**Flow:**
```
MS3 (8033)
  ↓ Feign lookup "location-service" in Eureka
Eureka (8761)
  ↓ Finds MS1 at 169.254.144.233:8081
MS3
  ↓ HTTP GET http://169.254.144.233:8081/api/villes/8
MS1 (8081)
  ↓ Returns: { id: 8, name: "Nabeul", latitude: 35.9, longitude: 10.76, timezone: "Africa/Tunis" }
MS3
  ↓ Uses coords to call OpenMeteo
OpenMeteo API
  ↓ Returns weather data
```

**Timeout:** 2s connect + 5s read (total 7s max)

**Failure Handling:**
- 404 Not Found → City doesn't exist in MS1
- 503 Service Unavailable → MS1 down
- Timeout → MS1 not responding
- **Action:** Throw exception, don't create sync config, return 503 to user

---

### MS3 → OpenMeteo (RestTemplate)

**When:** Synchronizing weather data for a city

**Code:**
```java
RestTemplate rest = new RestTemplate();
String OPEN_METEO_URL = "https://api.open-meteo.com/v1/forecast"
    + "?latitude={lat}&longitude={lon}"
    + "&hourly=temperature_2m,precipitation_probability,weather_code"
    + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code"
    + "&timezone={tz}&forecast_days={days}";

Map<String, Object> response = rest.getForObject(OPEN_METEO_URL, Map.class,
    35.9,              // latitude
    10.76,             // longitude
    "Africa/Tunis",    // timezone
    7                  // forecast_days
);
```

**Response Structure:**
```json
{
  "hourly": {
    "time": ["2026-12-27T10:00", "2026-12-27T11:00", ...],
    "temperature_2m": [9.6, 10.2, ...],
    "precipitation_probability": [15, 20, ...],
    "weather_code": [0, 1, ...]
  },
  "daily": {
    "time": ["2026-12-27", "2026-12-28", ...],
    "temperature_2m_max": [15.3, 16.1, ...],
    "temperature_2m_min": [8.2, 8.9, ...],
    "precipitation_probability_max": [30, 25, ...],
    "weather_code": [0, 1, ...]
  }
}
```

**Failure Handling:**
- Timeout → Mark status ECHEC, retry on next scheduler
- Invalid response → Mark status ECHEC
- **Action:** Log warning, don't throw (user gets 503)

---

### Frontend ↔ MS3 (Gateway)

**When:** User clicks city to see weather

**Request Path:**
```
Frontend (4200)
  → GET http://localhost:8085/api/forecasts/actuelle/8
  → (Gateway routes to forecast-service)
  → GET http://localhost:8033/api/forecasts/actuelle/8
  → Response: { temperature, humidity, wind, condition }
```

**Endpoints:**
- `GET /api/forecasts/actuelle/{villeId}` - Current weather
- `GET /api/forecasts/horaires/{villeId}` - 24-168 hourly
- `GET /api/forecasts/quotidiennes/{villeId}` - 7+ daily

**Response Headers:**
```
Access-Control-Allow-Origin: *
Access-Control-Allow-Credentials: true
Content-Type: application/json
```

**Status Codes:**
- **200:** Data found, returned successfully
- **503:** Auto-sync triggered but failed (no data available)
- **404:** City doesn't exist or invalid ID

---

## 2. ASYNCHRONOUS (Event-Driven) COMMUNICATION

### MS3 Publishes: previsions.actualisees

**When:** After successful synchronization of a city

**Code:**
```java
PrevisionsActualiseesEvent event = PrevisionsActualiseesEvent.builder()
    .cityId(ville.getId())                      // Long: 8
    .villeId(villeId)                           // String: "8"
    .cityName(ville.getName())                  // String: "Nabeul"
    .synchroniseLe(java.time.Instant.now())    // When sync completed
    .nombrePrevisionsHoraires(nbHoraires)       // 24, 48, 168, etc
    .nombrePrevisionsQuotidiennes(nbQuotidiennes) // 7, 10, etc
    .occurredAt(java.time.Instant.now())
    .build();

rabbitTemplate.convertAndSend(
    "skycast.events",           // Exchange
    "previsions.actualisees",   // Routing key
    event                       // Message (JSON)
);
```

**Message Flow:**
```
MS3 (8033)
  ↓ rabbitTemplate.convertAndSend()
RabbitMQ Broker (5672)
  ↓ Topic Exchange: skycast.events
  ↓ Routing key: previsions.actualisees
MS5 Queue: ms5.previsions-actualisees.queue
  ↓ @RabbitListener receives event
MS5 (8086)
  ↓ Calls MS3 REST: GET /api/forecasts/horaires/8
MS3 (8033)
  ↓ Returns hourly forecast data
MS5
  ↓ Applies thresholds → Creates alert
  ↓ Publishes: alert.created event
```

**Consumers:**
- **MS5 (Alerts):** Listens to create temperature/precipitation alerts
- **MS7 (Activity Planning):** May listen for activity verdict updates (future)

**Reliability:**
- Event is durable (survives RabbitMQ restart)
- If MS5 not running: message queued, delivered when MS5 starts
- If MS5 crashes: RabbitMQ keeps message until processed

---

### MS3 Consumes: location.city.stored

**When:** MS1 creates new city

**Code:**
```java
@RabbitListener(queues = "ms3.location-city-stored.queue")
public void onLocationCityStored(LocationCityStoredEvent event) {
    String villeId = String.valueOf(event.getCityId());
    
    // Auto-create sync config for new city
    ConfigurationSynchronisation config = configService.getOrCreateDefault(villeId);
    
    // On next scheduler run (3 hours or on demand), this city will be synced
    log.info("[MS3] Auto-created sync config for new city: villeId={}", villeId);
}
```

**Message Structure:**
```json
{
  "cityId": 9,
  "name": "Djerba",
  "latitude": 33.8,
  "longitude": 10.76,
  "timezone": "Africa/Tunis"
}
```

**Flow:**
```
MS1 (8081)
  ↓ Publishes: location.city.stored
RabbitMQ (5672)
  ↓ Routing key: location.city.stored
MS3 Queue: ms3.location-city-stored.queue
  ↓ @RabbitListener receives event
MS3 (8033)
  ↓ Creates default sync config
  ↓ Next sync cycle will fetch data for new city
```

**Reliability:**
- If MS3 not running: message queued
- When MS3 starts: processes all queued city.stored events
- Safe to process twice (idempotent: config already exists check)

---

## 3. INTERNAL MS3 COMMUNICATION

### Service Chain: Controller → Service → Repository → MongoDB

**Example: GET /api/forecasts/actuelle/8**

```
1. ForecastPublicController.getCurrentWeather("8")
   ↓
2. currentWeatherService.getCurrentWeather("8")
   ↓ MongoDB query: find by villeId
   ↓
3. If NO data found:
   ↓
4. autoSyncCity("8")
   ↓
5. concurrentSyncService.executeSyncLocked("8", () -> {
     configService.getOrCreateDefault("8")
     synchronisationService.forcerSynchronisation("8")
   })
   ↓
6. synchronisationService.forcerSynchronisation("8")
   ↓
7. VilleService.getVille("8")
   ↓ Feign call to MS1 (see above)
   ↓
8. RestTemplate call to OpenMeteo API
   ↓
9. SynchronisationService.persisterHoraires() / persisterQuotidiennes()
   ↓
10. MongoDB: insert/update forecast documents
    ↓
11. rabbitTemplate.convertAndSend() - publish event
    ↓
12. Return response to controller
    ↓
13. Controller returns 200 to gateway
    ↓
14. Frontend receives data
```

**Concurrency Lock (Mutex):**
```
Request 1: GET /api/forecasts/horaires/8
  → autoSyncCity("8")
  → ConcurrentSyncService acquires lock for city "8"
  → Starts sync...

Request 2: GET /api/forecasts/horaires/8 (simultaneous)
  → autoSyncCity("8")
  → ConcurrentSyncService waits for lock (blocked)
  → Once Request 1 releases lock → continues
  → Returns already-fetched data from MongoDB
```

**Result:** No duplicate syncs, no duplicate API calls

---

## 4. DATABASE COMMUNICATION

### MongoDB Operations

**Write:**
```java
// Upsert (update if exists, insert if new)
previsionHoraireService.upsertOpenMeteo(prevision)
// → Repository.save() with @Id set
// → MongoDB: db.prevision_horaires.insertOne() or updateOne()
```

**Read:**
```java
// Find by villeId
previsionHoraireService.getByVilleId("8")
// → Repository.findByVilleId("8")
// → MongoDB: db.prevision_horaires.find({ villeId: "8" })
// → Returns List<PrevisionHoraire>
```

**Collections:**
```
forecast_db/
  ├── prevision_horaires: 1000+ docs per city (hourly data)
  ├── prevision_quotidiennes: 7-10 docs per city (daily data)
  ├── current_weather: 1 doc per city (latest observation)
  └── configuration_synchronisations: 1 doc per city (sync config)
```

---

## 5. TIMING & SYNCHRONIZATION

### On-Demand Sync Timeline

```
T0: User clicks city
  ↓
T0+100ms: Frontend sends GET /api/forecasts/actuelle/8
  ↓
T0+150ms: Gateway routes to MS3
  ↓
T0+200ms: Controller checks MongoDB - no data
  ↓
T0+210ms: Lock acquired, sync starts
  ↓
T0+300ms: Feign call to MS1 (get coords)
  ↓
T0+500ms: OpenMeteo API call (fetch weather)
  ↓
T0+600ms: Parse response, save to MongoDB
  ↓
T0+700ms: Publish RabbitMQ event
  ↓
T0+750ms: Controller returns 200 response
  ↓
T0+850ms: Frontend renders weather card
  ↓
T0+1000ms: User sees data (1 second from click)
```

### Scheduled Sync Timeline

```
T0: Application starts
  ↓
T0+2s: AutoSyncScheduler initializes
  ↓
T0+2s: AutoSyncScheduler.onApplicationEvent() runs initial sync
  ↓
T0+120s: All active cities synced (depends on count)
  ↓
T0+3h: Next scheduled sync runs
  ↓
T0+6h: Next scheduled sync runs
  ↓
... (repeats every 3 hours)
```

---

## 6. ERROR RECOVERY

### Scenario: OpenMeteo API Timeout

```
1. SynchronisationService calls OpenMeteo
2. Timeout after 5 seconds (no response)
3. RestTemplate throws exception
4. Catch block: marquerEchec(config)
   → Sets status = "ECHEC"
   → Saves to MongoDB
5. Exception re-thrown
6. Controller catch block
7. User gets 503 Service Unavailable
8. Next scheduler run: retries cities with status ECHEC
9. User can retry manually
```

### Scenario: Duplicate RabbitMQ Event

```
1. Event published: previsions.actualisees for city 8
2. MS5 receives event, creates alert
3. Network hiccup: event redelivered (duplicate)
4. MS5 receives same event again
5. Guard: Check if alert already exists for this timestamp
6. Skip duplicate alert creation
```

---

## 7. CONFIGURATION PRECEDENCE

```
Default value in code
    ↑
application.properties
    ↑
System environment variable (EUREKA_URL, MONGODB_URI, etc)
    ↑
Command-line argument (--server.port=8033)
    ↑
Highest priority: JVM property (-Dserver.port=8033)
```

**Example:**
```bash
# Command-line override
java -jar forecast-service.jar \
  --eureka.client.service-url.defaultZone=http://my-eureka:8761/eureka \
  --spring.data.mongodb.uri=mongodb://my-mongo:27017/forecast_db

# Environment variable (Windows)
set EUREKA_URL=http://my-eureka:8761/eureka
set MONGODB_URI=mongodb://my-mongo:27017/forecast_db
java -jar forecast-service.jar
```

---

## 8. HEALTH CHECK SEQUENCE

**On startup, MS3 checks:**

```
1. MongoDB connection
   → If FAIL: Spring Boot startup fails (critical)
   
2. Eureka connectivity
   → If FAIL: Logs warning, retries every 30s
   → Service still starts but not registered
   
3. RabbitMQ connectivity
   → If FAIL: Logs warning, retries every 30s
   → Service still starts, events not published
   
4. Keycloak JWK endpoint
   → If FAIL: Lazy loaded, only fails on first JWT validation
   
5. AutoSyncScheduler
   → If FAIL: Scheduled syncs disabled (auto-sync still works)
```

**Healthy MS3:**
```
✅ MongoDB: Connected
✅ Eureka: Registered
✅ RabbitMQ: Connected
✅ Keycloak: Reachable (lazy)
✅ Scheduler: Running

GET /actuator/health → Status: UP
```

---

**Reference this document when integrating with MS3.**
