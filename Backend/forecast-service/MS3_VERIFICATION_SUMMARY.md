# MS3 (Forecast Service) - Verification Summary

**Date:** 26 décembre 2026  
**Responsable:** Ilef  
**Status:** ✅ **BUILD SUCCESS**

---

## 📋 Changements Appliqués

### 1. OpenFeign - Service VilleService ✅

**Fichiers modifiés:**
- ✅ `service/VilleService.java` (CRÉÉ) - Service unique pour appels MS1
- ✅ `client/dto/VilleDto.java` - Champs: `Long id`, `String name`, `Double latitude/longitude/timezone`, `@JsonIgnoreProperties`
- ✅ `exception/BadGatewayException.java` (CRÉÉ) - Exception 502 pour DecodeException
- ✅ `exception/GlobalExceptionHandler.java` - Handler pour BadGatewayException (502)
- ✅ `exception/ServiceUnavailableException.java` - Ajout constructeur avec cause
- ✅ `service/ActivitePlanifieeService.java` - Utilise VilleService.verifier()
- ✅ `service/ConfigurationSynchronisationService.java` - Utilise VilleService.verifier()
- ✅ `service/SynchronisationService.java` - Utilise VilleService.getVille()

**Fonctionnalités:**
- ✅ VilleService.verifier(villeId) - Vérifie existence ville sans retourner données
- ✅ VilleService.getVille(villeId) - Récupère VilleDto complet
- ✅ Validation villeId numérique (400 si non-numérique)
- ✅ Mapping erreurs Feign: 404 (NotFound), 409 (Conflict), 502 (DecodeException), 503 (autres)
- ✅ ms1.verification.enabled=true dans application.properties
- ✅ Feign timeouts: connectTimeout=2000ms, readTimeout=5000ms

---

### 2. RabbitMQ - Exchange, Queues et Événements ✅

**Fichiers modifiés:**
- ✅ `config/RabbitMQConfig.java` - Simplifié, utilise auto-config Spring Boot
- ✅ `messaging/event/LocationDeletedEvent.java` - Ajout cityId (Long), cityName, occurredAt (Instant)
- ✅ `messaging/event/PrevisionsActualiseesEvent.java` - Ajout cityId, cityName, occurredAt
- ✅ `messaging/LocationDeletedListener.java` - Idempotent (ignore si no ID)
- ✅ `service/SynchronisationService.java` - Publie événement avec tous champs requis
- ✅ `consumer/ForecastConsumer.java` - Utilise `app.rabbitmq.queue.atelier-notification`
- ✅ `producer/ForecastProducer.java` - Utilise `app.rabbitmq.queue.atelier-notification`

**Configuration RabbitMQ:**
- ✅ Exchange: `skycast.events` (TopicExchange, durable=true, autoDelete=false)
- ✅ Queue MS3: `ms3.location-deleted.queue` (binding: location.deleted)
- ✅ Queue Atelier: `ms3.atelier-notification.queue` (communication inter-instances)
- ✅ Jackson2JsonMessageConverter avec Boot's ObjectMapper
- ✅ default-requeue-rejected=false dans application.properties

**Événements:**
- ✅ LocationDeleted (consommé): cityId, villeId, cityName, occurredAt
- ✅ PrevisionsActualisees (publié): cityId, villeId, cityName, synchroniseLe, nbHoraires, nbQuotidiennes, occurredAt
- ✅ Listener idempotent: ignore événements sans ID, MongoDB deleteBy* idempotent
- ✅ Publication non bloquante: try-catch avec WARN si RabbitMQ down

---

### 3. DataInitializer - IDs Numériques ✅

**Fichier modifié:**
- ✅ `config/DataInitializer.java`

**Changements:**
- ✅ Supprimé toutes données "ville-tunis", "ville-paris", "ville-london"
- ✅ Crée seulement configs pour villeId "1" (Tunis) et "2" (Sousse)
- ✅ Aucune prévision/activité pré-chargée - utiliser POST /api/admin/sync/1
- ✅ Propriété `app.demo-data.enabled=true` pour activer/désactiver
- ✅ Message clair: "Run POST /api/admin/sync/1 to fetch forecasts"

---

### 4. Application.properties - Variables d'Environnement ✅

**Fichier modifié:**
- ✅ `src/main/resources/application.properties`

**Variables d'environnement ajoutées:**
```properties
server.port=${SERVER_PORT:8033}
spring.data.mongodb.uri=${MONGODB_URI:mongodb://localhost:27017/forecast_db}
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka}
spring.rabbitmq.host=${RABBITMQ_HOST:localhost}
spring.rabbitmq.port=${RABBITMQ_PORT:5672}
spring.rabbitmq.username=${RABBITMQ_USERNAME:guest}
spring.rabbitmq.password=${RABBITMQ_PASSWORD:guest}
spring.security.oauth2.resourceserver.jwt.issuer-uri=${KEYCLOAK_ISSUER_URI:http://localhost:8080/realms/SkyCast}
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=${KEYCLOAK_JWK_SET_URI:http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs}
ms1.verification.enabled=true
feign.client.config.default.connectTimeout=2000
feign.client.config.default.readTimeout=5000
app.demo-data.enabled=true
app.rabbitmq.queue.atelier-notification=ms3.atelier-notification.queue
```

---

### 5. Scheduler - Initial Delay ✅

**Fichier modifié:**
- ✅ `service/SchedulerService.java`

**Changement:**
- ✅ Ajout `initialDelayString = "PT1M"` au scheduler synchroniserVillesDues()
- ✅ Retry automatique des configs avec statut ECHEC

---

### 6. pom.xml - SpringDoc Upgrade ✅

**Fichier modifié:**
- ✅ `pom.xml`

**Changement:**
- ✅ springdoc-openapi-starter-webmvc-ui: 2.5.0 → 2.8.9

---

### 7. Gateway - Routes et Configuration ✅

**Fichiers modifiés (Backend/Getway/Getway/):**
- ✅ `src/main/resources/application.properties`
- ✅ `src/main/java/com/example/Getway/SecurityConfig.java`

**Changements Gateway:**
- ✅ Corrigé duplicate routes[2] - renommé les routes 0-6
- ✅ Utilisé `spring.cloud.gateway.server.webflux` prefix correct
- ✅ Ajout default filter: DedupeResponseHeader RETAIN_FIRST
- ✅ Ajout StripPrefix=1 pour route forecast-docs
- ✅ Variables d'environnement: EUREKA_URL, KEYCLOAK_ISSUER_URI, SKYCAST_SECURITY_ENABLED
- ✅ SecurityConfig: ajout permitAll pour `/forecast-service/v3/api-docs`

---

### 8. docker-compose.yml - Variables d'Environnement ✅

**Fichier modifié:**
- ✅ `docker-compose.yml` (racine du projet)

**Changements forecast-service:**
```yaml
environment:
  MONGODB_URI: mongodb://host.docker.internal:27017/forecast_db
  EUREKA_URL: http://eureka:8761/eureka
  RABBITMQ_HOST: host.docker.internal
  KEYCLOAK_ISSUER_URI: http://localhost:8080/realms/SkyCast
  KEYCLOAK_JWK_SET_URI: http://keycloak:8080/realms/SkyCast/protocol/openid-connect/certs
```

**Changements gateway:**
```yaml
environment:
  EUREKA_URL: http://eureka:8761/eureka/
  KEYCLOAK_ISSUER_URI: http://localhost:8080/realms/SkyCast
  SKYCAST_SECURITY_ENABLED: "true"
  SERVER_PORT: 8085
```

---

### 9. Documentation Mise à Jour ✅

**Fichiers modifiés:**
- ✅ `RABBITMQ_EVENTS.md` - Mise à jour avec nouveaux champs et queue atelier
- ✅ `ATELIER_RABBITMQ.md` - Mise à jour avec queue ms3.atelier-notification.queue
- ✅ `CONFORMITE_CONTRAT.md` - Déjà conforme

---

## 🏗️ Build Results

### MS3 (forecast-service)
```
[INFO] BUILD SUCCESS
[INFO] Total time:  20.161 s
[INFO] Finished at: 2026-12-26T13:39:23+01:00
```
✅ **48 source files compiled**  
✅ **JAR créé:** `Backend/forecast-service/target/forecast-service-1.0.0.jar`

### Gateway
```
[INFO] BUILD SUCCESS
[INFO] Total time:  12.430 s
[INFO] Finished at: 2026-12-26T13:40:30+01:00
```
✅ **4 source files compiled**  
✅ **JAR créé:** `Backend/Getway/Getway/target/Getway-0.0.1-SNAPSHOT.jar`

---

## ✅ Vérifications à Effectuer (Manuelles)

### 1. Démarrage Local (Dev Mode)

**Pré-requis:**
```bash
# 1. MongoDB
net start MongoDB
# Ou: mongod --dbpath C:\data\db

# 2. RabbitMQ
net start RabbitMQ
# UI: http://localhost:15672 (guest/guest)

# 3. Eureka
cd Backend\eureka
mvnw spring-boot:run

# 4. MS1 (location-service) avec PostgreSQL
cd Backend\location-service
mvnw spring-boot:run
```

**Démarrer MS3:**
```bash
cd Backend\forecast-service
mvnw spring-boot:run
```

**Vérifications:**
1. ✅ MS3 s'enregistre dans Eureka: http://localhost:8761
   - Application: `FORECAST-SERVICE`
   - Status: UP
   - Port: 8033

2. ✅ Logs MS3 - Pas d'erreurs au démarrage
   - DataInitializer crée 2 configs (villeId "1" et "2")
   - RabbitMQ: queues déclarées (ms3.location-deleted.queue, ms3.atelier-notification.queue)

3. ✅ RabbitMQ UI: http://localhost:15672
   - Exchange `skycast.events` existe (type: topic, durable)
   - Queue `ms3.location-deleted.queue` existe
   - Queue `ms3.atelier-notification.queue` existe
   - Binding: skycast.events → ms3.location-deleted.queue (routing key: location.deleted)

---

### 2. Test OpenFeign (MS1 Integration)

**Test 1: Vérifier ville existante**
```bash
curl -X POST http://localhost:8033/api/activities/mes \
  -H "Content-Type: application/json" \
  -d '{
    "villeId": "1",
    "titre": "Test Activity",
    "typeActivite": "RANDONNEE",
    "dateActivite": "2026-12-27"
  }'
```
**Attendu:** 201 Created (si MS1 running) OU 503 Service Unavailable (si ms1.verification.enabled=true et MS1 down)

**Test 2: Vérifier ville invalide**
```bash
curl -X POST http://localhost:8033/api/activities/mes \
  -H "Content-Type: application/json" \
  -d '{
    "villeId": "999",
    "titre": "Test Activity",
    "typeActivite": "RANDONNEE",
    "dateActivite": "2026-12-27"
  }'
```
**Attendu:** 404 Not Found - "Ville introuvable dans MS1 : 999"

**Test 3: Vérifier villeId non numérique**
```bash
curl -X POST http://localhost:8033/api/activities/mes \
  -H "Content-Type: application/json" \
  -d '{
    "villeId": "ville-tunis",
    "titre": "Test Activity",
    "typeActivite": "RANDONNEE",
    "dateActivite": "2026-12-27"
  }'
```
**Attendu:** 400 Bad Request - "villeId invalide : doit être numérique"

---

### 3. Test RabbitMQ Consumer (LocationDeleted)

**Dans RabbitMQ UI (http://localhost:15672):**

1. Aller dans **Queues** → `ms3.location-deleted.queue`
2. Cliquer **Publish message**
3. **Payload:**
```json
{
  "cityId": 999,
  "villeId": "999",
  "cityName": "Test Delete City",
  "occurredAt": "2026-12-26T13:00:00Z"
}
```
4. **Publish**

**Vérifier logs MS3:**
```
[MS3] LocationDeleted reçu pour villeId=999 cityName=Test Delete City
[MS3] Données supprimées pour villeId=999
```

**Test idempotence - publier 2x le même message:**
```json
{
  "cityId": 1,
  "villeId": "1",
  "cityName": "Tunis",
  "occurredAt": "2026-12-26T13:05:00Z"
}
```
**Attendu:** Les 2 messages sont consommés sans erreur (MongoDB deleteBy* est idempotent)

---

### 4. Test RabbitMQ Producer (PrevisionsActualisees)

**Synchroniser ville 1:**
```bash
curl -X POST http://localhost:8033/api/admin/sync/1
```

**Vérifier RabbitMQ UI:**
- Exchange `skycast.events` → **Message rates** doit montrer activité
- Routing key `previsions.actualisees` a été utilisé

**Vérifier logs MS3:**
```
[MS3] Synchronisation réussie pour villeId=1 – 24 horaires, 7 quotidiennes
[MS3] Événement PrevisionsActualisees publié pour villeId=1
```

**Payload attendu (si queue test liée):**
```json
{
  "cityId": 1,
  "villeId": "1",
  "cityName": "Tunis",
  "synchroniseLe": "2026-12-26T13:10:00Z",
  "nombrePrevisionsHoraires": 24,
  "nombrePrevisionsQuotidiennes": 7,
  "occurredAt": "2026-12-26T13:10:00Z"
}
```

---

### 5. Test Gateway

**Démarrer Gateway:**
```bash
cd Backend\Getway\Getway
mvnw spring-boot:run
```

**Vérifier Eureka:** Gateway s'enregistre comme `GATEWAY` sur port 8085

**Test routes MS3:**
```bash
# 1. GET forecast (public)
curl http://localhost:8085/api/forecasts/horaires/1

# 2. GET activities (needs token in production, public in dev)
curl http://localhost:8085/api/activities/mes

# 3. POST admin sync (needs ROLE_ADMIN in production)
curl -X POST http://localhost:8085/api/admin/sync/1

# 4. API Docs (public)
curl http://localhost:8085/forecast-service/v3/api-docs
```

**Attendu:** Toutes les requêtes sont routées vers MS3 (port 8033) via le Gateway

---

### 6. MongoDB Cleanup (IMPORTANT)

**Vérifier documents non-numériques:**
```bash
# Se connecter à MongoDB
mongosh forecast_db

# Chercher villeId non-numériques
db.previsionHoraire.find({ villeId: { $not: /^[0-9]+$/ } }).count()
db.previsionQuotidienne.find({ villeId: { $not: /^[0-9]+$/ } }).count()
db.activitePlanifiee.find({ villeId: { $not: /^[0-9]+$/ } }).count()
db.configurationSynchronisation.find({ villeId: { $not: /^[0-9]+$/ } }).count()
```

**Si des documents existent avec villeId="ville-tunis" etc., DEMANDER CONFIRMATION puis:**
```javascript
db.previsionHoraire.deleteMany({ villeId: { $not: /^[0-9]+$/ } })
db.previsionQuotidienne.deleteMany({ villeId: { $not: /^[0-9]+$/ } })
db.activitePlanifiee.deleteMany({ villeId: { $not: /^[0-9]+$/ } })
db.configurationSynchronisation.deleteMany({ villeId: { $not: /^[0-9]+$/ } })
```

---

## 📁 Fichiers pour Amira (Gateway)

**À envoyer à Amira:**

1. `Backend/Getway/Getway/src/main/resources/application.properties`
   - Routes 0-6 numérotées correctement
   - Prefix: `spring.cloud.gateway.server.webflux`
   - Default filter DedupeResponseHeader
   - Variables d'environnement

2. `Backend/Getway/Getway/src/main/java/com/example/Getway/SecurityConfig.java`
   - Ajout permitAll pour `/forecast-service/v3/api-docs`

---

## 📁 Fichiers Modifiés (Résumé)

### MS3 (Ilef)
```
Backend/forecast-service/
├── src/main/java/com/skycast/forecastservice/
│   ├── service/VilleService.java                    [CRÉÉ]
│   ├── service/ActivitePlanifieeService.java        [MODIFIÉ]
│   ├── service/ConfigurationSynchronisationService.java [MODIFIÉ]
│   ├── service/SynchronisationService.java          [MODIFIÉ]
│   ├── service/SchedulerService.java                [MODIFIÉ]
│   ├── exception/BadGatewayException.java           [CRÉÉ]
│   ├── exception/GlobalExceptionHandler.java        [MODIFIÉ]
│   ├── exception/ServiceUnavailableException.java   [MODIFIÉ]
│   ├── client/dto/VilleDto.java                     [MODIFIÉ]
│   ├── config/DataInitializer.java                  [MODIFIÉ]
│   ├── config/RabbitMQConfig.java                   [MODIFIÉ]
│   ├── messaging/event/LocationDeletedEvent.java    [MODIFIÉ]
│   ├── messaging/event/PrevisionsActualiseesEvent.java [MODIFIÉ]
│   ├── messaging/LocationDeletedListener.java       [MODIFIÉ]
│   ├── consumer/ForecastConsumer.java               [MODIFIÉ]
│   └── producer/ForecastProducer.java               [MODIFIÉ]
├── src/main/resources/application.properties        [MODIFIÉ]
├── pom.xml                                          [MODIFIÉ]
├── RABBITMQ_EVENTS.md                               [MODIFIÉ]
├── ATELIER_RABBITMQ.md                              [MODIFIÉ]
└── MS3_VERIFICATION_SUMMARY.md                      [CRÉÉ]
```

### Gateway (Amira)
```
Backend/Getway/Getway/
├── src/main/resources/application.properties        [MODIFIÉ]
└── src/main/java/com/example/Getway/SecurityConfig.java [MODIFIÉ]
```

### Shared
```
docker-compose.yml                                    [MODIFIÉ]
```

---

## ⚠️ Checks Non Effectués (Nécessitent Services Running)

Les vérifications suivantes n'ont PAS été effectuées car les services requis ne sont pas démarrés:

❌ Eureka registration (requires Eureka running)  
❌ MS1 integration via OpenFeign (requires MS1 + PostgreSQL running)  
❌ RabbitMQ event consumption (requires RabbitMQ running)  
❌ Gateway routing (requires Gateway + Eureka running)  
❌ MongoDB cleanup (requires MongoDB running)  
❌ Open-Meteo synchronization (requires internet + MS1 running)

**Ces checks doivent être effectués manuellement en suivant les instructions ci-dessus.**

---

## 🎯 Prochaines Étapes

1. ✅ **Démarrer services locaux** (MongoDB, RabbitMQ, Eureka, MS1)
2. ✅ **Démarrer MS3** et vérifier logs (pas d'erreurs)
3. ✅ **Vérifier Eureka** registration
4. ✅ **Tester OpenFeign** avec MS1 (villes 1, 2, 999, "ville-tunis")
5. ✅ **Tester RabbitMQ** consumer et producer
6. ✅ **Clean MongoDB** (si nécessaire après confirmation)
7. ✅ **Démarrer Gateway** et tester routes
8. ✅ **Synchroniser ville 1** via POST /api/admin/sync/1
9. ✅ **Envoyer fichiers à Amira** (Gateway application.properties et SecurityConfig.java)

---

## 📞 Contact

**Responsable MS3:** Ilef  
**Microservice:** forecast-service  
**Port:** 8033  
**Repository:** `Backend/forecast-service/`  

**Gateway (Amira):** port 8085  
**MS1 (Ahmed):** port 8081

---

**Date de vérification:** 26 décembre 2026 13:40  
**Build status:** ✅ SUCCESS  
**Compilation errors:** 0  
**Ready for testing:** ✅ YES
