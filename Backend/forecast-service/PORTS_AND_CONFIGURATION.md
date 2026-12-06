# ✅ Configuration des Ports - Forecast Service

## Résumé des Ports (Mise à jour)

### Microservices
- **Eureka Server** : `8761` ✅
- **API Gateway** : `8000` ✅ (Gateway de Yassmin mis à jour)
- **Forecast Service** : `8033` ✅ (CORRIGÉ de 8083 → 8033)
- **Favorites Service** : `8034` ✅

### Bases de données
- **MongoDB (Prévisions)** : `27017` ✅
- **RabbitMQ** : `5672` ✅

### Autres services
- **Keycloak** : `8180` ✅
- **MS1 (Location Service)** : `8081` ✅

---

## Configuration Eureka

Le **nouveau Eureka** (pull de l'équipe) est configuré correctement :

### application.properties
```properties
spring.application.name=eureka
server.port=8761
eureka.client.register-with-eureka=false
eureka.client.fetch-registry=false
```

### Versions Spring
- **Spring Boot** : `3.5.15`
- **Spring Cloud** : `2025.0.3`

### Services enregistrés automatiquement
- ✅ `forecast-service` (port 8033)
- ✅ `favorites-preferences-service` (port 8034)
- ✅ `gateway` (port 8000)

---

## Configuration Forecast Service

### Connexion Eureka
```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true
```

### MongoDB
```properties
spring.data.mongodb.uri=mongodb://localhost:27017/forecast_db
```

### Versions Spring (MISES À JOUR)
- **Spring Boot** : `3.5.15` ✅ (mis à jour pour matcher Eureka)
- **Spring Cloud** : `2025.0.3` ✅ (mis à jour pour matcher Eureka)

### Annotation Java
```java
@SpringBootApplication
@EnableDiscoveryClient  ✅
@EnableFeignClients
@EnableScheduling
public class ForecastServiceApplication { ... }
```

---

## Configuration API Gateway (Gateway de Yassmin)

**Emplacement** : `Backend/Getway/Getway/`  
**Port** : `8000` (mis à jour de 8085 → 8000)

### Connexion Eureka
```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka/
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
```

### Routes vers Forecast Service ✅ AJOUTÉES
```properties
# Forecasts endpoints
spring.cloud.gateway.routes[1].uri=lb://forecast-service
spring.cloud.gateway.routes[1].predicates[0]=Path=/api/forecasts/**

# Activities endpoints
spring.cloud.gateway.routes[2].uri=lb://forecast-service
spring.cloud.gateway.routes[2].predicates[0]=Path=/api/activities/**

# Admin endpoints
spring.cloud.gateway.routes[3].uri=lb://forecast-service
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/admin/**

# API Documentation
spring.cloud.gateway.routes[4].uri=lb://forecast-service
spring.cloud.gateway.routes[4].predicates[0]=Path=/forecast-service/v3/api-docs
```

### Versions Spring (MISES À JOUR)
- **Spring Boot** : `3.5.15` ✅
- **Spring Cloud** : `2025.0.3` ✅

### Load Balancer Config ✅ AJOUTÉ
```java
@LoadBalancerClients({
    @LoadBalancerClient(name = "favorites-preferences-service", 
                        configuration = FavoritesLoadBalancerConfig.class),
    @LoadBalancerClient(name = "forecast-service", 
                        configuration = ForecastLoadBalancerConfig.class)
})
```

---

## ✅ Checklist de démarrage

1. **Démarrer MongoDB** (port 27017)
   ```bash
   # Windows: vérifier que le service MongoDB est démarré
   net start MongoDB
   ```

2. **Démarrer Eureka Server** (port 8761)
   ```bash
   cd Backend/eureka
   mvnw.cmd spring-boot:run
   ```
   Vérifier : http://localhost:8761

3. **Démarrer Forecast Service** (port 8033)
   ```bash
   cd Backend/forecast-service
   mvn spring-boot:run
   ```
   Vérifier : http://localhost:8033/actuator/health

4. **Démarrer Favorites Service** (port 8034)
   ```bash
   cd Backend/favorites-preferences-service
   mvnw.cmd spring-boot:run
   ```

5. **Démarrer API Gateway** (port 8000)
   ```bash
   cd Backend/Getway/Getway
   mvnw.cmd spring-boot:run
   ```
   Vérifier : http://localhost:8000

6. **Vérifier l'enregistrement Eureka**
   - Ouvrir http://localhost:8761
   - Vous devriez voir :
     - ✅ `FORECAST-SERVICE` (port 8033)
     - ✅ `FAVORITES-PREFERENCES-SERVICE` (port 8034)
     - ✅ `GATEWAY` (port 8000)

---

## 🔄 Changements effectués

1. ✅ **Port forecast-service** : `8083` → `8033`
2. ✅ **Spring Boot forecast-service** : `3.2.5` → `3.5.15`
3. ✅ **Spring Cloud forecast-service** : `2023.0.1` → `2025.0.3`
4. ✅ **Supprimé** : `Backend/api-gateway/` (ancien gateway)
5. ✅ **Utilisé Gateway de Yassmin** : `Backend/Getway/Getway/`
6. ✅ **Port Gateway** : `8085` → `8000`
7. ✅ **Spring Boot Gateway** : `3.3.5` → `3.5.15`
8. ✅ **Spring Cloud Gateway** : `2023.0.3` → `2025.0.3`
9. ✅ **Ajouté routes forecast-service** dans Gateway
10. ✅ **Créé ForecastLoadBalancerConfig** dans Gateway

---

## 🎯 Prochaine étape

Commitez et pushez ces changements :

```bash
git status
git add Backend/Getway/Getway/
git add Backend/forecast-service/PORTS_AND_CONFIGURATION.md
git commit -m "feat: integrate forecast-service into Yassmin's gateway and update configurations"
git push origin ilef
```

---

## 📊 Architecture Finale

```
                    ┌─────────────────┐
                    │   Eureka        │
                    │   Port: 8761    │
                    └────────┬────────┘
                             │
        ┌────────────────────┼────────────────────┐
        │                    │                    │
        ▼                    ▼                    ▼
┌───────────────┐    ┌──────────────┐    ┌──────────────┐
│   Gateway     │    │  Forecast    │    │  Favorites   │
│   Port: 8000  │◄──▶│  Port: 8033  │    │  Port: 8034  │
└───────────────┘    └──────┬───────┘    └──────┬───────┘
                            │                    │
                            ▼                    ▼
                     ┌──────────────┐    ┌──────────────┐
                     │  MongoDB     │    │  MySQL       │
                     │  Port: 27017 │    │  Port: 3312  │
                     └──────────────┘    └──────────────┘
```

