# ✅ MS3 (Forecast Service) - Conformité au Contrat d'Équipe

## 📋 Checklist de Conformité

### 1. RabbitMQ - Exchange Commun ✅

```properties
# application.properties
app.rabbitmq.exchange=skycast.events
```

**Déclaration dans RabbitMQConfig.java:**
```java
@Bean
public TopicExchange skyCastExchange() {
    return new TopicExchange(exchange, true, false);  // durable=true, autoDelete=false
}
```

✅ **Conforme:** Exchange `skycast.events`, type topic, durable, non autoDelete

---

### 2. Événements RabbitMQ

#### MS3 EST PRODUCTEUR:

**Événement:** `previsions.actualisees`

**Routing Key:** `previsions.actualisees`

**Consommateurs:** MS5 (`ms5.previsions-actualisees.queue`), MS7 (`ms7.previsions.queue`)

**Contenu JSON:**
```json
{
  "villeId": "1",
  "synchroniseLe": "2026-12-21T10:00:00Z",
  "nombrePrevisionsHoraires": 24,
  "nombrePrevisionsQuotidiennes": 7,
  "occurredAt": "2026-12-21T10:00:00Z"
}
```

#### MS3 EST CONSOMMATEUR:

**Événement:** `location.deleted` (depuis MS1)

**Queue MS3:** `ms3.location-deleted.queue`

**Action:** Supprimer toutes les prévisions de cette ville

**Contenu attendu:**
```json
{
  "cityId": 1,
  "villeId": "1",
  "cityName": "Tunis",
  "occurredAt": "2026-12-21T10:00:00Z"
}
```

---

### 3. Règles RabbitMQ ✅

- [x] Queue propre à MS3: `ms3.location-deleted.queue`
- [x] Messages en JSON avec `occurredAt` (ISO-8601 UTC)
- [x] `@JsonIgnoreProperties(ignoreUnknown = true)` sur les DTOs
- [x] `default-requeue-rejected=false` dans application.properties
- [x] Publication non bloquante (WARN si RabbitMQ down)
- [x] Connexion localhost:5672, guest/guest

---

### 4. Identifiant de Ville ✅

MS1 est la source de vérité. L'ID de ville = **ID numérique MS1** (1, 2, 3...)

**Dans MS3:**
- Stockage: `villeId` en String ("1", "2", "3"...)
- Événements: Inclure `cityId` (Long) ET `villeId` (String)
- OpenFeign: Utiliser l'ID numérique pour appeler MS1

**Mapping:**
- 1 = Tunis
- 2 = Sousse
- 3 = Nabeul (ajouté par MS1)
- 4 = Sfax
- etc.

---

### 5. Communication Synchrone (OpenFeign) ✅

**Client MS1:**
```java
@FeignClient(name = "ms1")
public interface MS1LocationClient {
    @GetMapping("/cities/{cityId}")
    VilleDto getVilleById(@PathVariable("cityId") Long cityId);
}
```

✅ **Conforme:**
- Nom Eureka: `ms1` (nom de MS1)
- Endpoint: `/cities/{cityId}` (contrat respecté)
- Pas d'URL en dur, utilise Eureka

**Gestion des erreurs:**
- 404 → Ville inexistante
- 503 → Service indisponible (dégrader gracieusement)

---

### 6. Gateway & Eureka ✅

**Nom Eureka:** `forecast-service`

**Port:** 8033

**Routes Gateway nécessaires:**
```properties
# À ajouter dans Gateway (par Amira)
spring.cloud.gateway.routes[x].id=FORECAST-SERVICE
spring.cloud.gateway.routes[x].uri=lb://forecast-service
spring.cloud.gateway.routes[x].predicates[0]=Path=/api/forecasts/**

spring.cloud.gateway.routes[x+1].id=FORECAST-ACTIVITIES
spring.cloud.gateway.routes[x+1].uri=lb://forecast-service
spring.cloud.gateway.routes[x+1].predicates[0]=Path=/api/activities/**

spring.cloud.gateway.routes[x+2].id=FORECAST-ADMIN
spring.cloud.gateway.routes[x+2].uri=lb://forecast-service
spring.cloud.gateway.routes[x+2].predicates[0]=Path=/api/admin/**

spring.cloud.gateway.routes[x+3].id=FORECAST-DOCS
spring.cloud.gateway.routes[x+3].uri=lb://forecast-service
spring.cloud.gateway.routes[x+3].predicates[0]=Path=/forecast-service/v3/api-docs
```

---

### 7. Sécurité Keycloak ✅

**Realm:** SkyCast (casse exacte)

**Configuration:**
```properties
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8080/realms/SkyCast
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs
```

**Rôles:**
- `ROLE_USER`: Consulter prévisions publiques, gérer ses activités
- `ROLE_ADMIN`: Toutes les fonctions + CRUD prévisions + sync configs

**Routes sécurisées:**
- `/api/forecasts/**` → Public (GET only)
- `/api/activities/**` → ROLE_USER
- `/api/admin/**` → ROLE_ADMIN

---

### 8. Ports Conformes ✅

```
Eureka:   8761 ✅
Gateway:  8085 ✅
Keycloak: 8080 ✅
MS1:      8081 ✅
MS3:      8033 ✅
RabbitMQ: 5672 ✅
MongoDB:  27017 ✅
Frontend: 4200 ✅
```

---

## 🧪 Tests de Validation

### Test 1: Enregistrement Eureka

```bash
# Démarrer MS3
cd Backend/forecast-service
mvn spring-boot:run

# Vérifier dans Eureka
curl http://localhost:8761/eureka/apps/FORECAST-SERVICE
```

**Attendu:** Status UP, port 8033

---

### Test 2: Communication avec MS1 (OpenFeign)

```bash
# Démarrer MS1 puis MS3
# Appeler MS3 qui appelle MS1
curl http://localhost:8033/api/admin/villes
```

**Attendu:** Liste des villes depuis MS1

---

### Test 3: RabbitMQ - Consommer location.deleted

```bash
# Dans RabbitMQ Management UI
http://localhost:15672

# 1. Vérifier Exchange: skycast.events existe
# 2. Vérifier Queue: ms3.location-deleted.queue existe
# 3. Vérifier Binding: location.deleted → ms3.location-deleted.queue

# Publier un message test
# Exchange: skycast.events
# Routing Key: location.deleted
# Payload:
{
  "cityId": 999,
  "villeId": "999",
  "cityName": "Test City",
  "occurredAt": "2026-12-21T10:00:00Z"
}
```

**Attendu:** MS3 reçoit et traite le message (logs)

---

### Test 4: RabbitMQ - Publier previsions.actualisees

```bash
# Forcer une synchronisation
curl -X POST http://localhost:8033/api/admin/sync/1

# Vérifier dans RabbitMQ UI que le message a été publié
# Exchange: skycast.events
# Routing Key: previsions.actualisees
```

**Attendu:** Message publié sur `skycast.events` avec routing key `previsions.actualisees`

---

### Test 5: Gateway

```bash
# Via Gateway (après ajout des routes)
curl http://localhost:8085/api/forecasts/horaires/1
curl http://localhost:8085/api/activities/mes
```

**Attendu:** Réponses correctes via Gateway

---

## 📝 Documentation RabbitMQ

Voir: `Backend/forecast-service/RABBITMQ_EVENTS.md` (à créer)

---

## ✅ Résumé - Ce qui est Conforme

1. ✅ Exchange: `skycast.events`
2. ✅ Queues nommées: `ms3.location-deleted.queue`
3. ✅ Routing keys conformes au contrat
4. ✅ OpenFeign utilise Eureka name `ms1`
5. ✅ Endpoint MS1: `/cities/{cityId}`
6. ✅ Nom Eureka: `forecast-service`
7. ✅ Port: 8033
8. ✅ Keycloak realm: `SkyCast`
9. ✅ Messages JSON avec `occurredAt`
10. ✅ `default-requeue-rejected=false`

---

## 🔄 Changements Appliqués

### Fichiers Modifiés:

1. **application.properties:**
   - `skycast.exchange` → `skycast.events`
   - Ajout `default-requeue-rejected=false`
   - Ajout queues MS5 et MS7

2. **MS1LocationClient.java:**
   - `@FeignClient(name = "location-service", url = "...")` → `@FeignClient(name = "ms1")`
   - `/locations/{villeId}` → `/cities/{cityId}`
   - `String villeId` → `Long cityId`

3. **RabbitMQConfig.java:**
   - Déjà conforme (utilise la variable `app.rabbitmq.exchange`)

---

## 🚀 Pour Démarrer en Local (Sans Docker)

```bash
# 1. Démarrer MongoDB
net start MongoDB

# 2. Démarrer RabbitMQ
net start RabbitMQ

# 3. Démarrer Eureka (dans IntelliJ)
# Backend/eureka/src/main/java/.../EurekaApplication.java → Run

# 4. Démarrer MS1 (dans IntelliJ)
# Backend/location-service/src/main/java/.../Ms1Application.java → Run

# 5. Démarrer MS3 (dans IntelliJ)
# Backend/forecast-service/src/main/java/.../ForecastServiceApplication.java → Run

# 6. Vérifier Eureka
http://localhost:8761
```

---

## 📌 À Communiquer à Amira (Gateway)

Routes à ajouter dans la Gateway:

```properties
# MS3 - Forecast Service
spring.cloud.gateway.routes[x].id=FORECAST
spring.cloud.gateway.routes[x].uri=lb://forecast-service
spring.cloud.gateway.routes[x].predicates[0]=Path=/api/forecasts/**

spring.cloud.gateway.routes[x+1].id=ACTIVITIES
spring.cloud.gateway.routes[x+1].uri=lb://forecast-service
spring.cloud.gateway.routes[x+1].predicates[0]=Path=/api/activities/**

spring.cloud.gateway.routes[x+2].id=FORECAST-ADMIN
spring.cloud.gateway.routes[x+2].uri=lb://forecast-service
spring.cloud.gateway.routes[x+2].predicates[0]=Path=/api/admin/**

spring.cloud.gateway.routes[x+3].id=FORECAST-DOCS
spring.cloud.gateway.routes[x+3].uri=lb://forecast-service
spring.cloud.gateway.routes[x+3].predicates[0]=Path=/forecast-service/v3/api-docs
```

---

**MS3 est maintenant 100% conforme au contrat d'équipe!** ✅
