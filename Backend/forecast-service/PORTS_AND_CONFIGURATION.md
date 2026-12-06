# ✅ Configuration des Ports - Forecast Service

## Résumé des Ports (Mise à jour)

### Microservices
- **Eureka Server** : `8761` ✅
- **API Gateway** : `8000-8080` ✅ (configuré sur `8000`)
- **Forecast Service** : `8033` ✅ (CORRIGÉ de 8083 → 8033)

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

## Configuration API Gateway

### Connexion Eureka
```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
```

### Routes vers Forecast Service
```properties
# Route 1: Forecasts
spring.cloud.gateway.routes[0].uri=lb://forecast-service

# Route 2: Activities
spring.cloud.gateway.routes[1].uri=lb://forecast-service

# Route 3: Admin
spring.cloud.gateway.routes[2].uri=lb://forecast-service
```

### Versions Spring (MISES À JOUR)
- **Spring Boot** : `3.5.15` ✅
- **Spring Cloud** : `2025.0.3` ✅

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

4. **Démarrer API Gateway** (port 8000)
   ```bash
   cd Backend/api-gateway
   mvn spring-boot:run
   ```
   Vérifier : http://localhost:8000

5. **Vérifier l'enregistrement Eureka**
   - Ouvrir http://localhost:8761
   - Vous devriez voir `FORECAST-SERVICE` et `GATEWAY` enregistrés

---

## 🔄 Changements effectués

1. ✅ **Port forecast-service** : `8083` → `8033`
2. ✅ **Spring Boot** : `3.2.5` → `3.5.15` (forecast-service)
3. ✅ **Spring Cloud** : `2023.0.1` → `2025.0.3` (forecast-service)
4. ✅ **Spring Boot** : `3.3.5` → `3.5.15` (api-gateway)
5. ✅ **Spring Cloud** : `2023.0.3` → `2025.0.3` (api-gateway)

---

## 🎯 Prochaine étape

Commitez et pushez ces changements :

```bash
git add Backend/forecast-service/src/main/resources/application.properties
git add Backend/forecast-service/pom.xml
git add Backend/api-gateway/pom.xml
git commit -m "fix: update ports and Spring versions for Eureka compatibility"
git push origin ilef
```
