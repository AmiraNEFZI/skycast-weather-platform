# ✅ API Gateway Configuration - SkyCast

## Configuration Overview

**Port** : `8000` (updated from 8085)  
**Eureka Server** : `http://localhost:8761/eureka/`  
**Spring Boot** : `3.5.15` (updated for Eureka compatibility)  
**Spring Cloud** : `2025.0.3` (updated for Eureka compatibility)

---

## Registered Microservices

### 1. Favorites & Preferences Service
- **Service Name** : `favorites-preferences-service`
- **Base Path** : `/favorites/**`
- **Rewrite** : `/favorites/{segment}` → `/api/{segment}`
- **Load Balancer** : Random

### 2. Forecast Service (MS3)
- **Service Name** : `forecast-service`
- **Port** : `8033`
- **Routes** :
  - `/api/forecasts/**` → Forecast endpoints
  - `/api/activities/**` → Activity planning endpoints
  - `/api/admin/**` → Admin endpoints
  - `/forecast-service/v3/api-docs` → OpenAPI documentation
- **Load Balancer** : Random

---

## Routes Configuration

```properties
# Favorites Service
spring.cloud.gateway.routes[0].id=FAVORITES
spring.cloud.gateway.routes[0].uri=lb://favorites-preferences-service
spring.cloud.gateway.routes[0].predicates[0]=Path=/favorites/**

# Forecast Service - Forecasts
spring.cloud.gateway.routes[1].id=FORECAST-FORECASTS
spring.cloud.gateway.routes[1].uri=lb://forecast-service
spring.cloud.gateway.routes[1].predicates[0]=Path=/api/forecasts/**

# Forecast Service - Activities
spring.cloud.gateway.routes[2].id=FORECAST-ACTIVITIES
spring.cloud.gateway.routes[2].uri=lb://forecast-service
spring.cloud.gateway.routes[2].predicates[0]=Path=/api/activities/**

# Forecast Service - Admin
spring.cloud.gateway.routes[3].id=FORECAST-ADMIN
spring.cloud.gateway.routes[3].uri=lb://forecast-service
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/admin/**

# Forecast Service - API Docs
spring.cloud.gateway.routes[4].id=FORECAST-DOCS
spring.cloud.gateway.routes[4].uri=lb://forecast-service
spring.cloud.gateway.routes[4].predicates[0]=Path=/forecast-service/v3/api-docs
```

---

## Load Balancer Configuration

The gateway uses **Random Load Balancer** strategy for both services:

- `FavoritesLoadBalancerConfig.java` - for favorites-preferences-service
- `ForecastLoadBalancerConfig.java` - for forecast-service

```java
@LoadBalancerClients({
    @LoadBalancerClient(name = "favorites-preferences-service", 
                        configuration = FavoritesLoadBalancerConfig.class),
    @LoadBalancerClient(name = "forecast-service", 
                        configuration = ForecastLoadBalancerConfig.class)
})
```

---

## Testing Routes

### Direct Forecast Service (port 8033)
```bash
# Health check
curl http://localhost:8033/actuator/health

# Get forecasts
curl http://localhost:8033/api/forecasts/hourly
```

### Through Gateway (port 8000)
```bash
# Get forecasts via gateway
curl http://localhost:8000/api/forecasts/hourly

# Get activities via gateway
curl http://localhost:8000/api/activities

# Admin endpoints via gateway
curl http://localhost:8000/api/admin/forecasts
```

### Check Service Registration
```bash
# Open Eureka Dashboard
http://localhost:8761

# You should see:
# - GATEWAY (port 8000)
# - FORECAST-SERVICE (port 8033)
# - FAVORITES-PREFERENCES-SERVICE (port 8034)
```

---

## Startup Order

1. **Eureka Server** (port 8761)
   ```bash
   cd Backend/eureka
   mvnw.cmd spring-boot:run
   ```

2. **Forecast Service** (port 8033)
   ```bash
   cd Backend/forecast-service
   mvn spring-boot:run
   ```

3. **Favorites Service** (port 8034)
   ```bash
   cd Backend/favorites-preferences-service
   mvnw.cmd spring-boot:run
   ```

4. **API Gateway** (port 8000)
   ```bash
   cd Backend/Getway/Getway
   mvnw.cmd spring-boot:run
   ```

---

## Changes Made

1. ✅ Deleted old `Backend/api-gateway` folder
2. ✅ Updated Gateway port from `8085` → `8000`
3. ✅ Upgraded Spring Boot from `3.3.5` → `3.5.15`
4. ✅ Upgraded Spring Cloud from `2023.0.3` → `2025.0.3`
5. ✅ Added forecast-service routes (forecasts, activities, admin, docs)
6. ✅ Created `ForecastLoadBalancerConfig.java`
7. ✅ Updated `GetwayApplication.java` with `@LoadBalancerClients`

---

## Architecture

```
┌─────────────────┐
│   Frontend      │
│   Port: 4200    │
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  API Gateway    │  ← YOU ARE HERE
│   Port: 8000    │
└────────┬────────┘
         │
    ┌────┴────┐
    ▼         ▼
┌──────┐  ┌──────────┐
│Favs  │  │Forecast  │
│8034  │  │8033      │
└──────┘  └──────────┘
    │         │
    ▼         ▼
┌────────────────────┐
│  Eureka Server     │
│    Port: 8761      │
└────────────────────┘
```
