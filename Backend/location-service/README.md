# MS1 — Location & Geocoding Service

SkyCast microservice that owns the geographic catalogue: cities, countries, time zones and
coordinates. It integrates with the external **Open-Meteo Geocoding API** and publishes location
events to RabbitMQ.

- Port: **8081**
- Database: **PostgreSQL** (`skycast_location`)
- Exchange: **`skycast.events`** (topic, durable)
- External API: `https://geocoding-api.open-meteo.com/v1/search`

---

## 1. Prerequisites

- Java 17+
- PostgreSQL 14+
- RabbitMQ 3.x (management plugin recommended)
- (optional) Eureka on port 8761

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

Flyway creates the schema (`V1`), adds `ville_id` (`V2`) and seeds a small starter catalogue
(`V3`: Tunis, Sousse, Sfax, Monastir, La Marsa, Ariana, Paris).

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
| `GET` | `/cities/{cityId}` | City by BIGINT id (the id MS4 stores as `locationId`) |
| `GET` | `/cities/by-ville/{villeId}` | City by String id (e.g. `/cities/by-ville/sfax`) |
| `GET` | `/cities/nearby?latitude=&longitude=&radius=` | Cities within `radius` km (default 50) |
| `GET` | `/cities/geocode?name=&count=` | Read-only Open-Meteo results (nothing persisted) |

### Admin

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

### Integration aliases

Other services use these paths:

| Consumer | Endpoint | Notes |
|---|---|---|
| MS3 | `GET /locations/{villeId}` | String identifier, e.g. `/locations/sfax` |
| MS4 | `GET /api/locations/cities/{cityId}` | BIGINT identifier used by MS4's `LocationService` |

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

`villeId` is optional: when omitted, a unique slug is generated from the name
(`"La Marsa"` → `"la-marsa"`). On update the existing `villeId` is kept stable.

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

---

## 4. RabbitMQ contract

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
| `location.notifications` | `skycast.events` / `notification.processed` | Replies from MS5 |

MS1 never declares the queues of MS2/MS3/MS4/MS5/MS7: each service declares and binds its own queue.

### `location.deleted` payload

Published **after commit** (`@TransactionalEventListener(AFTER_COMMIT)`), built **before** the delete:

```json
{
  "cityId": 3,
  "villeId": "sfax",
  "cityName": "Sfax",
  "occurredAt": "2026-12-19T10:15:30Z"
}
```

- `cityId` (`Long`) — used by MS4 to remove favorites / clear `defaultLocationId`.
- `villeId` (`String`) — used by MS2/MS3 (same identifier as `/locations/{villeId}`).
- Content type: `application/json`.
- If RabbitMQ is down, the delete still succeeds and a `WARN` is logged.

### `location.city.stored` payload

```json
{
  "cityId": 3,
  "villeId": "sfax",
  "openMeteoId": 2467454,
  "name": "Sfax",
  "countryCode": "TN",
  "timezone": "Africa/Tunis",
  "latitude": 34.7406,
  "longitude": 10.7603
}
```

### Seed `villeId` values

| City | `villeId` |
|---|---|
| Tunis | `tunis` |
| Sousse | `sousse` |
| Sfax | `sfax` |
| Monastir | `monastir` |
| La Marsa | `la-marsa` |
| Ariana | `ariana` |
| Paris | `paris` |

> Troubleshooting: if startup fails with `PRECONDITION_FAILED`, an exchange named
> `skycast.events` already exists on your broker with different arguments. Delete it in the
> RabbitMQ UI (**Exchanges**) and restart MS1.

---

## 5. Manual test checklist

1. Start RabbitMQ and MS1. In http://localhost:15672 → **Exchanges**, `skycast.events` (topic, durable) must exist.
2. Create a test queue `test.ms1` and bind it to `skycast.events` with routing key `location.deleted`.
3. Delete a city with an admin Bearer token: `DELETE http://localhost:8081/admin/cities/{id}`
   (`Authorization: Bearer <access_token>` from Keycloak, realm `SkyCast`, role `admin`).
4. **Queues → test.ms1 → Get messages**: you should see
   `{"cityId":..,"villeId":"..","cityName":"..","occurredAt":".."}` with
   `content_type: application/json`.
5. Negative test: stop RabbitMQ, delete a city. The deletion must still return `204` and the log must
   contain a `WARN` about the publish failure.

### Gateway route (port 8085)

MS1 is exposed through the Gateway in
`Backend/Getway/Getway/src/main/resources/application.properties`:

```properties
# MS1 - Location & Geocoding Service (no path rewrite: MS1 serves these paths at the root)
spring.cloud.gateway.routes[1].id=LOCATION
spring.cloud.gateway.routes[1].uri=lb://ms1
spring.cloud.gateway.routes[1].predicates[0]=Path=/cities,/cities/**,/locations/**,/api/locations/**,/admin/cities,/admin/cities/**,/admin/countries,/admin/countries/**,/admin/timezones,/admin/timezones/**
```

`lb://ms1` uses Eureka: start the Eureka server (`Backend/eureka`), MS1 and the Gateway.
Requests through the Gateway: `http://localhost:8085/cities?name=Sfax`,
`http://localhost:8085/admin/cities`, `http://localhost:8085/locations/sfax`.
The Gateway is secured with Keycloak (realm `SkyCast`, see `keycloak/DocsKeycloak/KEYCLOAK_SETUP.md`):

- Public `GET`s (`/cities/**`, `/locations/**`, `/api/locations/**`) work without a token.
- `/admin/**` requires a valid Bearer token with the `admin` role: no token gives **401**,
  a `user` token gives **403**, an `admin` token gives **200/201/204**.

---

## 6. Notes for consumers

> Full hand-off document for MS2/MS3/MS4/MS5/MS7 (API + RabbitMQ + test steps, in French):
> [`MS1_CONSUMER_CONTRACT.md`](MS1_CONSUMER_CONTRACT.md)

- `id` is a `BIGINT` and is the reference MS4 stores as `locationId`.
- `villeId` is a **stable String slug** (e.g. `sfax`) and is what MS2/MS3 should use.
- A city can be renamed without changing its `villeId`.
- The `irrigation-service` consumer currently expects a raw `String` body. Per the agreed contract,
  MS1 publishes **JSON**; that consumer should read the `villeId` field from the JSON payload.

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
token → **200/201/204**. The Gateway enforces authentication too, but its defaults stay on
`http://localhost:8080/realms/SkyCast`; set
`SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` and
`SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI` only if your Keycloak runs elsewhere
(for example during a local test).
