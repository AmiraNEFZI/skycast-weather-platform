# MS1 — Location & Geocoding Service

SkyCast microservice that owns the geographic catalogue: cities, countries, time zones and
coordinates. It integrates with the external **Open-Meteo Geocoding API** and publishes location
events to RabbitMQ.

- Eureka name: **`ms1`**
- Port: **8081**
- Database: **PostgreSQL** (`skycast_location`)
- Exchange: **`skycast.events`** (topic, durable)
- Synchronous calls: **OpenFeign** client to MS2 **`irrigation-service`** via Eureka (see A§5)
- External API: `https://geocoding-api.open-meteo.com/v1/search`
- Shared Eureka (`8761`) and Gateway (`8085`) come from Amira's copies (`Backend/eureka` and
  `Backend/Getway` from `origin/Amira`); MS1 registers itself as `ms1` in Eureka and its Gateway
  route + public GET permissions are configured in `Backend/Getway` (see §5).

---

## 1. Prerequisites

- Java 17+
- PostgreSQL 14+
- RabbitMQ 3.x (management plugin recommended)
- Shared Eureka server on port 8761 (`Backend/eureka`) so the Gateway can resolve `lb://ms1`
- Shared Gateway on port 8085 (`Backend/Getway`) — optional when calling MS1 directly on 8081
- MS2 `irrigation-service` on port 9082 and registered in Eureka — only needed for
  `GET /cities/{cityId}/restrictions` (if MS2 is down, that route returns `503`)
- Keycloak realm `SkyCast` on port 8080 for admin routes (see §7)

## 1 bis. Docker (image MS1 + bloc compose)

Le service fournit :

- `Dockerfile` multi-stage (build Maven 17 -> runtime JRE 17 Alpine, utilisateur non-root `skycast`,
  port `8081`, healthcheck `GET /actuator/health`)
- `.dockerignore` (exclut `target/`, `.env`, `.git`, etc.)
- `.env.example` (valeurs fictives, à copier en `.env` jamais commité)
- `docker-compose.ms1.yml` : bloc à envoyer à l'intégrateur pour le compose commun
  (ne pas modifier le compose commun soi-même)

Construire et taguer l'image (remplacer `<compte-dockerhub>` par le compte Docker Hub) :

```bash
cd Backend/location-service
docker build -t <compte-dockerhub>/skycast-ms1:1.0 .
# Vérification locale possible avec un tag simple :
docker build -t skycast-ms1:1.0 .
```

Pousser l'image publique (après `docker login` et validation) :

```bash
docker push <compte-dockerhub>/skycast-ms1:1.0
```

Variables d'environnement lues par le conteneur (toutes surchargeables via `.env`) :

| Variable | Valeur par défaut locale | Valeur conteneur (`.env.example`) |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/skycast_location` | `jdbc:postgresql://ms1-postgres:5432/skycast_location` |
| `DB_USERNAME` | `postgres` | `postgres` |
| `DB_PASSWORD` | *(vide)* | `postgres` (fictif) |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `localhost` / `5672` | `rabbitmq` / `5672` |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `guest` / `guest` | `guest` / `guest` |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | `http://eureka:8761/eureka/` |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8080/realms/SkyCast` | `http://keycloak:8180/realms/SkyCast` |
| `KEYCLOAK_JWK_SET_URI` | `http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs` | `http://keycloak:8180/realms/SkyCast/protocol/openid-connect/certs` |

> Keycloak : le fichier `keycloak/realm-export.json` reste la référence commune, sans secrets.
> Les tokens émis par le Keycloak Windows (`8080`) sont refusés par les conteneurs qui attendent
> ceux du Keycloak exposé sur `8180`. Adapter `KEYCLOAK_ISSUER_URI` / `KEYCLOAK_JWK_SET_URI` au
> nom de service et au hostname réels du Keycloak du compose commun.

Exemple de lancement du conteneur seul contre l'infrastructure locale (PostgreSQL/RabbitMQ déjà
démarrés, Keycloak sur `localhost:8180`) :

```bash
docker run --rm -p 8081:8081 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/skycast_location \
  -e DB_PASSWORD=postgres \
  -e RABBITMQ_HOST=host.docker.internal \
  -e RABBITMQ_USERNAME=guest -e RABBITMQ_PASSWORD=guest \
  -e EUREKA_URL=http://host.docker.internal:8761/eureka/ \
  -e KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/SkyCast \
  -e KEYCLOAK_JWK_SET_URI=http://host.docker.internal:8180/realms/SkyCast/protocol/openid-connect/certs \
  skycast-ms1:1.0
```

Contrôle rapide : `GET http://localhost:8081/actuator/health` doit répondre
`{"status":"UP"}`.

---

## 2. Quick start (Docker for PostgreSQL + RabbitMQ)

```bash
cd Backend/location-service
docker compose up -d
```

This starts:

| Service | URL / port | Credentials |
|---|---|---|
| PostgreSQL | `localhost:5432` | `postgres` / `postgres`, db `skycast_location` |
| RabbitMQ | `localhost:5672` | `guest` / `guest` |
| RabbitMQ UI | http://localhost:15672 | `guest` / `guest` |

Then run the service:

```bash
# Windows PowerShell
$env:DB_PASSWORD="postgres"
.\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
DB_PASSWORD=postgres ./mvnw spring-boot:run
```

Flyway creates the schema (`V1`), adds the legacy slug column `ville_id` (`V2`) and seeds a small
starter catalogue (`V3`: Tunis, Sousse, Sfax, Monastir, La Marsa, Ariana, Paris).

### Using your own PostgreSQL

The service reads these environment variables (defaults in parentheses):

| Variable | Default |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/skycast_location` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | *(empty)* |
| `RABBITMQ_HOST` | `localhost` |
| `RABBITMQ_PORT` | `5672` |
| `RABBITMQ_USERNAME` | `guest` |
| `RABBITMQ_PASSWORD` | `guest` |
| `EUREKA_URL` | `http://localhost:8761/eureka/` |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8080/realms/SkyCast` |
| `KEYCLOAK_JWK_SET_URI` | `http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs` |

Example when your PostgreSQL listens on 5433:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5433/skycast_location"
$env:DB_PASSWORD="your_password"
.\mvnw.cmd spring-boot:run
```

---

## 3. REST API

### Public (user)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/cities?name=` | Search the catalogue; imports from Open-Meteo when there is no local match |
| `GET` | `/cities/{cityId}` | **Canonical** city lookup by BIGINT id (the id MS4 stores as `locationId`) |
| `GET` | `/cities/by-ville/{villeId}` | Legacy lookup by MS1 slug (e.g. `/cities/by-ville/sfax`) |
| `GET` | `/cities/nearby?latitude=&longitude=&radius=` | Cities within `radius` km (default 50) |
| `GET` | `/cities/geocode?name=&count=` | Read-only Open-Meteo results (nothing persisted) |
| `GET` | `/cities/{cityId}/alerts` | Active city alerts mirrored asynchronously from MS5 (`alert.issued` / `alert.cancelled`), most recent first; `404` if the city is unknown |

### Authenticated (requires Keycloak Bearer token with role `user` or `admin`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/cities/{cityId}/restrictions` | Active watering restrictions for a city. MS1 validates the city locally (`404` if unknown), then calls MS2 `irrigation-service` through OpenFeign + Eureka with the numeric `villeId` (e.g. `"6"`), forwarding the caller's Bearer token. Error translation: `404` not found, `409` conflict, `502` unreadable MS2 response, `503` MS2 unavailable, `401/403` if MS2 refuses the token. |

### Admin (requires Keycloak Bearer token with role `admin`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/admin/cities?name=&page=&size=` | Paginated catalogue |
| `GET` | `/admin/cities/{cityId}` | City by id |
| `POST` | `/admin/cities` | Create a city (`201`) |
| `PUT` | `/admin/cities/{cityId}` | Update a city (`200`) |
| `DELETE` | `/admin/cities/{cityId}` | Delete a city, publish `location.deleted` (`204`) |
| `GET` | `/admin/countries` | List countries |
| `POST` | `/admin/countries` | Create a country (`201`) |
| `PUT` | `/admin/countries/{countryId}` | Update a country |
| `DELETE` | `/admin/countries/{countryId}` | Delete if no city references it (`204`) |
| `GET` | `/admin/timezones` | List time zones |
| `POST` | `/admin/timezones` | Create a time zone (`201`) |
| `PUT` | `/admin/timezones/{timezoneId}` | Update a time zone |
| `DELETE` | `/admin/timezones/{timezoneId}` | Delete if no city references it (`204`) |
| `POST` | `/admin/cities/validate` | Validate a set of candidate records |
| `POST` | `/admin/cities/detect-duplicates` | Detect duplicates (name/country, Open-Meteo id, coordinates) |

### Integration aliases (legacy, kept temporarily)

The team contract (§5) says other services must call the canonical `GET /cities/{cityId}`.
The old aliases still exist for compatibility:

| Consumer | Legacy endpoint | Notes |
|---|---|---|
| MS3 | `GET /locations/{villeId}` | MS1 legacy slug, e.g. `/locations/sfax` — switch to `/cities/{cityId}` |
| MS4 | `GET /api/locations/cities/{cityId}` | BIGINT id — switch to `/cities/{cityId}` |

### Create/update city example

```json
{
  "name": "Sfax",
  "latitude": 34.7406,
  "longitude": 10.7603,
  "countryId": 1,
  "timezoneId": 1,
  "openMeteoId": 2467454,
  "villeId": "sfax"
}
```

`villeId` in the REST request/response is MS1's **legacy slug** (optional on creation: when omitted,
a unique slug is generated from the name, e.g. `"La Marsa"` → `"la-marsa"`; kept stable on updates).
The **project-wide identifier** defined by the team contract is the numeric `cityId`/`id`. In
RabbitMQ events (and in MS2–MS7), `villeId` is the same numeric id written as a String (`"3"`).

### City response example

```json
{
  "id": 3,
  "villeId": "sfax",
  "name": "Sfax",
  "latitude": 34.7406,
  "longitude": 10.7603,
  "countryId": 1,
  "countryCode": "TN",
  "country": "Tunisie",
  "timezoneId": 1,
  "timezone": "Africa/Tunis",
  "openMeteoId": null
}
```

REST keeps exactly the existing MS1 fields: `id` (numeric project city identifier), `name`
(city name) and `villeId` (legacy slug). RabbitMQ events use the team contract field names:
`cityId`, `villeId` (the same numeric id as text), `cityName` and `occurredAt`.

---

## 4. RabbitMQ contract

> Full event documentation following the team model: [`RABBITMQ_EVENTS.md`](RABBITMQ_EVENTS.md).

### One exchange for the whole platform

```java
public static final String EXCHANGE = "skycast.events"; // TopicExchange, durable=true, autoDelete=false
```

MS1 **publishes**:

| Routing key | When | Payload |
|---|---|---|
| `location.deleted` | A city is deleted | `LocationDeletedEvent` |
| `location.city.stored` | A city is created/updated/imported | `CityStoredEvent` |

MS1 **consumes** on its own queue:

| Queue | Exchange / routing key | Purpose |
|---|---|---|
| `location.notifications` | `skycast.events` / `notification.processed` | Replies from MS5 after `location.deleted` |
| `location.alerts.issued` | `skycast.events` / `alert.issued` | City alerts issued by MS5 (read model) |
| `location.alerts.cancelled` | `skycast.events` / `alert.cancelled` | City alerts cancelled by MS5 (read model) |

MS1 never declares the queues of MS2/MS3/MS4/MS5/MS7: each service declares and binds its own queue.
The listener rejects invalid messages without requeue
(`spring.rabbitmq.listener.simple.default-requeue-rejected=false` and
`factory.setDefaultRequeueRejected(false)` in `RabbitMQConfig`).

### `location.deleted` payload

Published **after commit** (`@TransactionalEventListener(AFTER_COMMIT)`), built **before** the delete:

```json
{
  "cityId": 6,
  "villeId": "6",
  "cityName": "Sfax",
  "occurredAt": "2026-12-19T10:15:30Z"
}
```

- `cityId` (`Long`) — project city id; used by MS4 to remove favorites / clear `defaultLocationId`.
- `villeId` (`String`) — **the same value as `cityId`, written as text** (contract §4), used by
  MS2/MS3/MS4/MS5/MS7.
- `cityName` (`String`) — city name at deletion time.
- `occurredAt` (`Instant`, ISO-8601 UTC).
- Content type: `application/json`.
- If RabbitMQ is down, the delete still succeeds and a `WARN` is logged (same for every MS1 event).

### `location.city.stored` payload

```json
{
  "cityId": 6,
  "villeId": "6",
  "cityName": "Sfax",
  "occurredAt": "2026-12-19T10:15:30Z",
  "openMeteoId": 2467454,
  "name": "Sfax",
  "countryCode": "TN",
  "timezone": "Africa/Tunis",
  "latitude": 34.7406,
  "longitude": 10.7603
}
```

`cityId`, `villeId`, `cityName` and `occurredAt` are the contract fields. `openMeteoId`,
`countryCode`, `timezone`, `latitude`, `longitude` are additional context. `name` is kept as a
legacy alias of `cityName` so existing consumers do not lose a field (contract §3 rule 4).

### `notification.processed` reply (MS5 → MS1)

MS1 consumes this event from `location.notifications` with the typed DTO
`NotificationProcessedEvent` (unknown JSON fields are ignored and the sender's Java class name is
never used):

```json
{
  "cityId": 6,
  "villeId": "6",
  "status": "processed",
  "occurredAt": "2026-12-19T23:00:00Z"
}
```

Handling is log-only and therefore idempotent; malformed JSON is rejected and not requeued.

### `alert.issued` / `alert.cancelled` (MS5 → MS1)

MS5 publishes city alert lifecycle events; MS1 consumes them on its own durable queues
`location.alerts.issued` (key `alert.issued`) and `location.alerts.cancelled` (key
`alert.cancelled`) and maintains the `city_alerts` read model exposed by
`GET /cities/{cityId}/alerts`.

```json
// routing key: alert.issued
{
  "alertId": 101,
  "cityId": 6,
  "villeId": "6",
  "cityName": "Sfax",
  "alertType": "HEATWAVE",
  "severity": "HIGH",
  "title": "Canicule",
  "message": "Températures supérieures à 40°C attendues",
  "occurredAt": "2026-12-26T10:00:00Z"
}
```

```json
// routing key: alert.cancelled
{
  "alertId": 101,
  "cityId": 6,
  "villeId": "6",
  "reason": "Fin de l'épisode de canicule",
  "occurredAt": "2026-12-26T18:00:00Z"
}
```

- `alertId`, city reference (`cityId` and/or numeric `villeId`), `alertType`/`severity`
  (`issued`) and `occurredAt` are required; invalid messages are rejected without requeue.
- Idempotent upsert by `alertId`; `occurredAt` ordering prevents stale events from overwriting
  newer state (a cancellation received before its issue still blocks older issue replays).
- Unknown fields are ignored. Full producer contract (MS5 code + tests):
  [`MS5_ALERTS_TO_MS1_CONTRACT.md`](MS5_ALERTS_TO_MS1_CONTRACT.md).

### Seed legacy slugs (`ville_id` column)

| City | Legacy slug |
|---|---|
| Tunis | `tunis` |
| Sousse | `sousse` |
| Sfax | `sfax` |
| Monastir | `monastir` |
| La Marsa | `la-marsa` |
| Ariana | `ariana` |
| Paris | `paris` |

> Numeric `id`s depend on database insertion order; the contract identifier in events is always
> `cityId` (Long) and the same value as text in `villeId`. **Do not use the legacy slug as the
> project identifier.**

> Troubleshooting: if startup fails with `PRECONDITION_FAILED`, an exchange named
> `skycast.events` already exists on your broker with different arguments. Delete it in the
> RabbitMQ UI (**Exchanges**) and restart MS1.

---

## 5. Manual test checklist

1. Start RabbitMQ and MS1. In http://localhost:15672 → **Exchanges**, `skycast.events` (topic, durable) must exist.
2. Create a test queue `test.ms1` and bind it to `skycast.events` with routing key `location.deleted`
   (and optionally `location.city.stored`).
3. Create/delete a city with an admin Bearer token through the Gateway (`http://localhost:8085/admin/cities`)
   or directly on MS1 (`http://localhost:8081/admin/cities`)
   (`Authorization: Bearer <access_token>` from Keycloak, realm `SkyCast`, role `admin`).
4. **Queues → test.ms1 → Get messages**: you should see
   `{"cityId":6,"villeId":"6","cityName":"Sfax","occurredAt":"..."}` with
   `content_type: application/json`, `exchange: skycast.events`, `routing_key: location.deleted`.
5. Negative test: stop RabbitMQ, delete a city. The deletion must still return `204` and the log must
   contain a `WARN` about the publish failure.
6. Optional listener test: publish `{"cityId":6,"villeId":"6","status":"processed","occurredAt":"..."}`
   to `skycast.events` with routing key `notification.processed`; MS1 logs `MS5 reply received`.
   Publishing invalid JSON must not requeue the message.
7. OpenFeign test: with Eureka, Keycloak and MS2 `irrigation-service` running and a valid
   `user`/`admin` token, call `GET /cities/6/restrictions` on MS1 (or through Gateway). A known
   city returns MS2's active restrictions array; an unknown city returns `404`; stopping MS2
   returns `503` with `{"status":503,"detail":"Irrigation service is currently unavailable..."}`.

### Eureka and Gateway (shared copies from Amira)

Eureka (`Backend/eureka`, port 8761) and Gateway (`Backend/Getway`, port 8085) are the shared team
copies from Amira's branch (per her hand-off, MS1 completed the missing MS1 config there). MS1
contains its Eureka client registration:

```properties
spring.application.name=ms1
server.port=8081
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka/}
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true
```

The Gateway now has the MS1 route (route index 2, after FAVORITES and IRRIGATION, no path rewrite):

```properties
spring.cloud.gateway.routes[2].id=LOCATION
spring.cloud.gateway.routes[2].uri=lb://ms1
spring.cloud.gateway.routes[2].predicates[0]=Path=/cities,/cities/**,/locations/**,/api/locations/**,/admin/cities,/admin/cities/**,/admin/countries,/admin/countries/**,/admin/timezones,/admin/timezones/**
```

Its `SecurityConfig` permits public GETs for MS1 catalogue reads (no token needed; `/admin/**`
still requires a valid Bearer token on both Gateway and MS1, and MS1 enforces `ROLE_ADMIN`):

```java
.pathMatchers(HttpMethod.GET,
        "/cities", "/cities/**",
        "/locations/**",
        "/api/locations/**").permitAll()
```

Start Eureka, MS1 and the Gateway, then requests go through `http://localhost:8085`:
`/cities?name=Sfax`, `/cities/6`, `/locations/...`, `/admin/cities`. MS1 is also reachable directly
on `http://localhost:8081`.

### Synchronous call to MS2 (OpenFeign + Eureka)

MS1 has an OpenFeign client (`client/IrrigationClient.java`) for MS2:

```java
@FeignClient(name = "irrigation-service") // Eureka name, never a hardcoded URL/port
public interface IrrigationClient {
    @GetMapping("/api/irrigation/restrictions/actives")
    List<RestrictionResponse> activeRestrictions(@RequestParam("villeId") String villeId);
}
```

- `GET /cities/{cityId}/restrictions` requires a `user` or `admin` Bearer token (MS2 requires it)
  and returns the list of `RestrictionResponse` (`id`, `villeId`, `dateDebut`, `dateFin`, `motif`,
  `creePar`, `statut`).
- `config/IrrigationFeignConfig` forwards the caller's `Authorization` header to MS2 so MS2 applies
  the same Keycloak permissions (no service account needed).
- `application.properties` sets short Feign timeouts:
  `spring.cloud.openfeign.client.config.irrigation-service.connect-timeout=2000`,
  `read-timeout=5000`.
- Errors are translated by `service/IrrigationService`: `404` / `409` / `502` / `503` (and
  `401`/`403` if MS2 rejects the token), as RFC 9457 `ProblemDetail`. Failure to reach MS2 never
  crashes MS1 or affects the existing public catalogue endpoints.

Test without Gateway (MS2 + Eureka + Keycloak running, valid token with role `user` or `admin`):

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8081/cities/6/restrictions
```

Or through Gateway: `http://localhost:8085/cities/6/restrictions` (same header).

---

## 6. Notes for consumers

> Full hand-off document for MS2/MS3/MS4/MS5/MS7 (API + RabbitMQ + test steps, in French):
> [`MS1_CONSUMER_CONTRACT.md`](MS1_CONSUMER_CONTRACT.md)

- `id` is a `BIGINT` and is the project city identifier.
- In RabbitMQ events, `villeId` is **the same value as `cityId`, written as text** (`"6"`), as
  required by the team contract (§4). The REST `villeId` field keeps its existing legacy slug
  value so the current MS1 API is unchanged; use the numeric `id` (and canonical
  `GET /cities/{cityId}`) as the project identifier.
- A city can be renamed without changing its `id` (nor its legacy slug).
- The `irrigation-service` consumer currently expects a raw `String` body / old slug `villeId`.
  Per the agreed contract, MS1 publishes **JSON**; consumers must parse the JSON and use the numeric
  `villeId`/`cityId` value (MS2 must migrate accordingly).

## 7. Security

MS1 is an OAuth2 **resource server** for the SkyCast Keycloak realm, like `irrigation-service`:

- `config/KeycloakJwtConverter.java` maps Keycloak `realm_access.roles` / `resource_access.*.roles`
  to `ROLE_USER` / `ROLE_ADMIN`.
- `config/SecurityConfig.java` keeps catalogue reads public (`GET /cities/**`, `/locations/**`,
  `/api/locations/**`, actuator health) and restricts `/admin/**` to `ROLE_ADMIN`
  (also enforced with `@PreAuthorize("hasRole('ADMIN')")` on the admin controllers).
- Admin controllers no longer need any custom header; the caller only sends the Bearer token.

Environment overrides (defaults in `application.properties`, no secret needed):

| Variable | Default |
|---|---|
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8080/realms/SkyCast` |
| `KEYCLOAK_JWK_SET_URI` | `http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs` |

Expected statuses: no token on `/admin/**` → **401**, valid `user` token → **403**, valid `admin`
token → **200/201/204**. The shared Gateway is also secured with Keycloak (realm `SkyCast`); its
MS1 route is configured, public MS1 GETs are permitted on the Gateway, and `/admin/**` requires a
valid Bearer token on both Gateway and MS1 (with `admin` role checked by MS1).
