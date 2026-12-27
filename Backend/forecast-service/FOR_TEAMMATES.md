# 📚 MS3 Documentation for Your Teammates

**Everything your teammates need to know when pulling your MS3 code.**

---

## 📋 Documentation Files Overview

Your team can find complete documentation in this directory:

| File | Purpose | Read Time | Audience |
|------|---------|-----------|----------|
| **[README.md](README.md)** | Service overview & reference | 15 min | Everyone |
| **[QUICK_START.md](QUICK_START.md)** | Get running in 5 minutes | 5 min | New developers |
| **[MS3_CONTRACT.md](MS3_CONTRACT.md)** | Complete service contract | 30 min | Integrating with MS3 |
| **[COMMUNICATION_PATTERNS.md](COMMUNICATION_PATTERNS.md)** | How MS3 talks to other services | 20 min | Understanding architecture |

---

## 🚀 For Your Teammates: Quick Reference

### "I want to run MS3 locally"
→ Read **[QUICK_START.md](QUICK_START.md)** (5 minutes)

### "I need to integrate my service with MS3"
→ Read **[MS3_CONTRACT.md](MS3_CONTRACT.md)** sections 4-6 (REST API, Dependencies)

### "I need to understand what MS3 publishes/consumes"
→ Read **[COMMUNICATION_PATTERNS.md](COMMUNICATION_PATTERNS.md)** sections 1-2 (RabbitMQ)

### "I want to understand how MS3 works internally"
→ Read **[README.md](README.md)** (Architecture overview)

### "I'm having issues running MS3"
→ Check **[README.md](README.md)** Troubleshooting section

---

## 📌 What Your Teammates MUST Know

### 1. MS3 Port (FIXED)
```
❌ DO NOT CHANGE PORT 8033
MS3 always runs on port 8033
If your service needs to reach MS3: http://localhost:8033 or via gateway
If gateway routing fails: check that MS3 is on 8033
```

### 2. Service Name (FIXED)
```
Eureka name: forecast-service
Feign @FeignClient(name = "forecast-service")
Never change this or service discovery breaks
```

### 3. Startup Dependencies
```
MUST be running before MS3:
✅ PostgreSQL (for Keycloak)
✅ Keycloak (for JWT)
✅ MongoDB (for data)
✅ RabbitMQ (for events)
✅ Eureka (for discovery)

Nice to have:
⚠️ Gateway (optional, can call MS3 directly)
```

### 4. What MS3 Publishes (RabbitMQ)
```
Event: previsions.actualisees
When: After successful sync of a city
To: MS5 (Alerts service) listens on ms5.previsions-actualisees.queue
Payload: cityId, villeId, cityName, synchroniseLe, numberOfForecasts

Your service receiving this?
→ See COMMUNICATION_PATTERNS.md section 2 (Async Communication)
```

### 5. What MS3 Needs (RabbitMQ)
```
Event: location.city.stored
From: MS1 (Location service)
Queue: ms3.location-city-stored.queue
Action: Auto-create sync config for new cities
```

### 6. REST API (3 Public Endpoints)
```
GET /api/forecasts/actuelle/{villeId}       → Current weather
GET /api/forecasts/horaires/{villeId}       → Hourly forecasts (24-168 hours)
GET /api/forecasts/quotidiennes/{villeId}   → Daily forecasts (7+ days)

No authentication required
No rate limiting
Automatically triggers sync if no data

Your service needs forecast data?
→ Call these endpoints, MS3 handles the rest
```

### 7. Admin API (2 Secure Endpoints)
```
POST /api/admin/sync/{villeId}       → Force sync (requires JWT + admin role)
GET /api/admin/sync-configs          → List configs (requires JWT + admin role)

Only for admins
Requires Keycloak JWT token with admin role
```

---

## 🔄 Integration Checklist

If your service integrates with MS3:

- [ ] Read MS3_CONTRACT.md completely
- [ ] Understand which REST endpoints you need
- [ ] Know which RabbitMQ events you'll consume/produce
- [ ] Test locally with all dependencies running
- [ ] Check error handling (MS3 returns 503 if data unavailable)
- [ ] Configure timeouts appropriately
- [ ] Handle both success and failure cases

---

## 🐛 Common Issues & Fixes

### Issue: "Connection refused on port 8033"
**Solution:** 
- Check if MS3 is running: `curl http://localhost:8033/actuator/health`
- Check if something else is on port 8033: `netstat -ano | findstr :8033`
- Kill competing process or start MS3

### Issue: "Service not registered in Eureka"
**Solution:**
- Check Eureka is running: `curl http://localhost:8761`
- Wait 10-30 seconds for registration
- Check MS3 logs: "Registering application FORECAST-SERVICE"

### Issue: "No forecast data returned (503)"
**Solution:**
- Check MongoDB is running: `mongosh localhost:27017`
- Check OpenMeteo API is reachable: `curl https://api.open-meteo.com/v1/forecast?latitude=35.9&longitude=10.76`
- Check MS3 logs for sync errors

### Issue: "RabbitMQ connection fails"
**Solution:**
- Start RabbitMQ: `rabbitmq-server` or Docker
- Check it's on port 5672: `telnet localhost 5672`
- If optional for local testing, comment out RabbitMQ config

---

## 📞 Communication Diagram

```
Your Service ← → MS3 ← → Other Services
     ↓            ↓
(HTTP/REST) (RabbitMQ)
  
Your Service REST calls:
  GET http://localhost:8033/api/forecasts/actuelle/8
    ↓
  MS3 ForecastPublicController
    ↓
  Returns: { temperature, humidity, wind, condition }

Your Service RabbitMQ listening:
  Queue: your-service-queue
  Binding: previsions.actualisees routing key
  Receives: PrevisionsActualiseesEvent
    ↓
  Your service processes event
    ↓
  Calls MS3 REST to get hourly data
    ↓
  Creates alert if threshold exceeded
```

---

## 📂 Directory Structure

```
Backend/forecast-service/
├── README.md                    ← START HERE
├── QUICK_START.md              ← 5-min setup
├── MS3_CONTRACT.md             ← Complete contract
├── COMMUNICATION_PATTERNS.md   ← Architecture details
├── FOR_TEAMMATES.md            ← This file
├── pom.xml                      ← Maven dependencies
├── src/main/java/...           ← Source code
├── src/main/resources/
│   └── application.properties   ← Configuration
└── src/test/java/...           ← Tests
```

---

## 🔐 Security Notes

**Public Endpoints:**
- No authentication required
- Safe for everyone to call
- No rate limiting
- Use via Gateway or direct HTTP

**Admin Endpoints:**
- Requires JWT token from Keycloak
- Requires `admin` role in token
- Returns 401 if invalid token
- Returns 403 if insufficient role

**Database:**
- MongoDB accessed only by MS3 (locally)
- No external clients should access
- Use MS3 REST API instead

---

## 🎯 Key Principles

**Your teammates should understand:**

1. **Idempotency:** Safe to call sync multiple times
   - Same result each time
   - No duplicate data in DB
   - Uses upsert (update or insert)

2. **Concurrency:** Only 1 sync per city at a time
   - Mutex prevents duplicates
   - 10 simultaneous requests = 1 sync execution
   - Others wait and get data from cache

3. **Graceful Degradation:** Never crashes
   - OpenMeteo down → 503 (retry later)
   - MongoDB down → 503 (can't save)
   - RabbitMQ down → event not sent (but sync continues)

4. **Automatic Everything:**
   - Auto-sync when user clicks city
   - Auto-refresh every 3 hours
   - Auto-create configs for new cities
   - Your service just calls the API

5. **Event-Driven:**
   - MS3 publishes to RabbitMQ
   - MS5 consumes and creates alerts
   - Decoupled: MS3 doesn't know about MS5
   - Async: Publish is non-blocking

---

## 📧 Getting Help

**Questions about MS3?**
- Ask: **@Ilef** in team chat
- Read: **[MS3_CONTRACT.md](MS3_CONTRACT.md)** first
- Check: **[COMMUNICATION_PATTERNS.md](COMMUNICATION_PATTERNS.md)**

**Found a bug?**
- Report to: Ilef
- Include: Error message, stack trace, steps to reproduce

**Want to contribute?**
- Branch from: `ilef`
- Create PR with: description + test cases
- Ask for review from: Ilef

---

## ✅ Verification

After pulling MS3, verify it's working:

```bash
# 1. Compile
./mvnw clean package -DskipTests

# 2. Run
java -jar target/forecast-service-1.0.0.jar

# 3. Check health
curl http://localhost:8033/actuator/health

# 4. Test API
curl http://localhost:8033/api/forecasts/actuelle/8

# 5. Check Eureka
curl http://localhost:8761 | grep forecast-service
# Should show: "status": "UP"
```

If all 5 pass → MS3 is ready to integrate!

---

## 🎓 Learning Path

**For new team members:**

1. **Day 1:** Read [README.md](README.md) (understand what MS3 does)
2. **Day 2:** Read [QUICK_START.md](QUICK_START.md) (get it running)
3. **Day 3:** Read [MS3_CONTRACT.md](MS3_CONTRACT.md) sections 1-6 (API & dependencies)
4. **Day 4:** Read [COMMUNICATION_PATTERNS.md](COMMUNICATION_PATTERNS.md) (understand integrations)
5. **Day 5:** Integrate your service with MS3 (put it all together)

**For experienced developers:**
- Skim [README.md](README.md)
- Jump to [MS3_CONTRACT.md](MS3_CONTRACT.md) section 4 (REST API)
- Or [COMMUNICATION_PATTERNS.md](COMMUNICATION_PATTERNS.md) section 2 (RabbitMQ)

---

## 📋 Checklist Before Integrating

Your teammates should complete this before integrating:

- [ ] All dependencies running (see [MS3_CONTRACT.md](MS3_CONTRACT.md) section 6)
- [ ] MS3 successfully started on port 8033
- [ ] Verified health: `curl http://localhost:8033/actuator/health`
- [ ] Tested API endpoint: `curl http://localhost:8033/api/forecasts/actuelle/8`
- [ ] Read the relevant documentation sections
- [ ] Understand error responses (503, 404, etc.)
- [ ] Configured timeouts in their service
- [ ] Ready to handle RabbitMQ events (if needed)

---

**Last Updated:** 2026-12-27  
**Branch:** `ilef`  
**Version:** 1.0.0  
**Status:** ✅ Production Ready

**Share this with your team!**
