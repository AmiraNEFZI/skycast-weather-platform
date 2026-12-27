# MS3 Quick Start Guide (5 minutes)

## For Teammates Pulling Your Code

### Step 1: Clone the Branch
```bash
git fetch origin ilef:ilef
git checkout ilef
cd Backend/forecast-service
```

### Step 2: Ensure Dependencies Are Running
```bash
# Check these are UP before starting MS3:
- Eureka (port 8761) → http://localhost:8761
- RabbitMQ (port 5672) → http://localhost:15672 (admin)
- MongoDB (port 27017)
- MS1 (port 8081)
- Keycloak (port 8080)
```

### Step 3: Build & Start
```bash
# Build
./mvnw clean package -DskipTests

# Run
java -jar target/forecast-service-1.0.0.jar

# Or run from IDE: ForecastServiceApplication.java
```

### Step 4: Verify It's Running
```bash
# Check health
curl http://localhost:8033/actuator/health

# Check Eureka registration
curl http://localhost:8761 | grep forecast-service

# Test API
curl http://localhost:8033/api/forecasts/actuelle/8
# Response should be: temperature, humidity, wind, condition
```

### Step 5: Test End-to-End
1. Open browser → http://localhost:4200
2. Select a city (e.g., Nabeul)
3. Should see weather card with real data (not demo)
4. If "Chargement des prévisions…" message → auto-sync is running
5. Data should appear in 1-3 seconds

---

## Quick Reference

| What | Where | Command |
|------|-------|---------|
| Check if running | Health | `curl http://localhost:8033/actuator/health` |
| View logs | Console | Watch application startup logs |
| Test endpoint | Postman/curl | `curl http://localhost:8033/api/forecasts/actuelle/8` |
| Force sync | Admin API | `curl -X POST http://localhost:8033/api/admin/sync/8 -H "Authorization: Bearer <token>"` |
| Check Eureka | Web | http://localhost:8761 (look for forecast-service status UP) |
| Check RabbitMQ | Web | http://localhost:15672 (guest/guest) |
| View MongoDB | Compass | mongodb://localhost:27017/forecast_db |

---

## Common Issues

**"Connection refused" on port 8033?**
- Another service using port 8033
- Kill the process: `lsof -i :8033 | grep LISTEN | awk '{print $2}' | xargs kill`

**"Eureka not responding"?**
- Start Eureka first: `java -jar eureka-server.jar`

**"No forecast data returned"?**
- Check MongoDB is running: `mongosh localhost:27017`
- Check OpenMeteo API is reachable: `curl https://api.open-meteo.com/v1/forecast?latitude=35.9&longitude=10.76`

**"RabbitMQ connection fails"?**
- Start RabbitMQ: `rabbitmq-server` or Docker container

---

## Important Notes

⚠️ **DO NOT CHANGE:**
- Port 8033 (hardcoded)
- Service name `forecast-service` (Eureka discovery)
- Exchange name `skycast.events` (team contract)

✅ **SAFE TO CONFIGURE:**
- MongoDB URI (via env var MONGODB_URI)
- Eureka URL (via env var EUREKA_URL)
- RabbitMQ credentials (via env vars)
- Feign timeouts (in application.properties)

✅ **AUTO-RUNS:**
- Auto-sync on user city selection ✓
- Periodic refresh every 3 hours ✓
- Event publishing to MS5 ✓

---

## Next Steps

1. Read the full contract: `MS3_CONTRACT.md`
2. Check the API endpoints: See section 4 in contract
3. Understand the architecture: See contract section 8-11
4. Test integration with your MS
5. Ask questions if something unclear

---

**Questions?** Check MS3_CONTRACT.md or ask Ilef in chat.
