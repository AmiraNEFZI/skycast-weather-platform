# Notifications and alerts

Spring Boot service registered in Eureka as `notification-alert-service`.

## Implemented

- Alert-rule CRUD owned by the authenticated Keycloak subject (enabled by the `local` profile, used in Docker and local runs).
- Keycloak JWT validation and `user`/`admin` role checks.
- Alert-channel subscriptions persisted per owned rule (`APPLICATION`, `COURRIEL`). `APPLICATION` is active by default, including for existing rules, and disabling it suppresses weather-alert notifications. `COURRIEL` is stored as a preference only; no email provider is configured.
- Personal notification list, unread count and mark-as-read operations.
- RabbitMQ consumers for `favorite.added`, `irrigation.reserve.low`, `irrigation.restriction.published`, `irrigation.bilan.computed`, `air-quality.updated`, `previsions.actualisees`, and `location.deleted`. City deletion removes that city's alert rules (with their subscriptions) and public alert state idempotently.
- PostgreSQL uniqueness on recipient, notification type and reference; duplicate creation handles concurrent insertions.
- Angular alerts page for rules, channels and notifications through the shared Gateway.

## Weather alert profiles and current integration

The forecast consumer and its queue are active only under one of these profiles:

- `forecast-rest`: reads hourly forecasts from `forecast-service` through Eureka (`/api/forecasts/horaires/{villeId}`).
- `forecast-fixtures`: uses the bundled synthetic city-1 fixture for local testing.

In Docker Compose, the `ms5` profile sets `SPRING_PROFILES_ACTIVE=local,forecast-rest` by default. Set `MS5_SPRING_PROFILES_ACTIVE=local,forecast-fixtures` to test the forecast consumer with the bundled fixture instead.

Producers in the integrated stack:

- `Backend/forecast-service` (MS3) publishes `previsions.actualisees` after each successful Open-Meteo synchronization and exposes the hourly forecasts read by `forecast-rest`.
- `Backend/air-quality-uv-service` (MS6) publishes `air-quality.updated`, which MS5 consumes to evaluate AQI and UV rules.
- MS4 publishes `favorite.added` and MS2 publishes the `irrigation.*` events.

Application subscriptions suppress forecast, AQI and UV in-app notifications; `COURRIEL` sends forecast, AQI and UV rule alerts through the configured SMTP relay. In the shared Compose stack, Mailpit captures these emails locally (see [Courriels d'alerte](#courriels-dalerte-en-développement)). `location.deleted` removes the deleted city's alert rules and public alert state; automatic Favorite alert activation, push delivery and SMS are not implemented. Deleting a rule removes its subscriptions; notification updates require Actualiser.

Public city alerts (`alert.issued` / `alert.cancelled`) are generated from the same hourly forecast snapshot and consumed by MS1; see `RABBITMQ_EVENTS.md` for criteria and payloads.

## Local setup

Start PostgreSQL, RabbitMQ, Keycloak and Eureka. Activate Spring profile `local` to expose the existing rule CRUD and instance diagnostics, plus `forecast-fixtures` or `forecast-rest` to enable forecast consumption. Example: `SPRING_PROFILES_ACTIVE=local,forecast-fixtures`. Default HTTP port is 8095; another instance can use `-Dserver.port=8096`.

Set these variables in your local run configuration, never in Git:

- `DB_PASSWORD`: PostgreSQL password.
- `RABBITMQ_PASSWORD`: RabbitMQ password.

Current defaults in `application.properties`:

- PostgreSQL: `localhost:5435` / `notifications_db`, user `skycast` (the Docker Compose database is exposed on host port `5436`).
- RabbitMQ: `localhost:5672`, user `skycast`, virtual host `/`.
- Eureka: `http://localhost:8761/eureka/`.
- JWT issuer: `http://localhost:8080/realms/SkyCast`.

Use recipients' real Keycloak subject IDs in test events. No credentials, user records or tokens are included.

## HTTP API

All business operations require a valid Bearer token with realm role `user` or `admin`. Ownership is always enforced, including for admins.

| Method | Path | Purpose |
|---|---|---|
| GET | /api/notifications | Current user's notifications, newest first |
| GET | /api/notifications/non-lues/count | Unread count, returned as `nombre` |
| GET | /api/notifications/{id} | Current user's notification |
| PATCH | /api/notifications/{id}/lecture | Mark owned notification as read |
| POST / GET | /api/alertes/regles | Create / list owned rules |
| GET / PUT / DELETE | /api/alertes/regles/{id} | Read / replace / delete owned rule |
| PATCH | /api/alertes/regles/{id}/activation?active=false | Change rule activation |
| GET | /api/alertes/abonnements | List the current user's rule-channel subscriptions |
| POST | /api/alertes/regles/{regleId}/abonnements?canal=APPLICATION\|COURRIEL | Subscribe an owned rule to a channel |
| PUT | /api/alertes/regles/{regleId}/abonnements/{canal}?active=true\|false | Enable or disable a channel for an owned rule |
| DELETE | /api/alertes/abonnements/{id} | Disable an owned subscription |

## Gateway integration

The shared Gateway routes `/api/notifications/**` and `/api/alertes/**` to `lb://notification-alert-service` and exposes `/notifications/v3/api-docs` for Swagger UI. It preserves `Authorization` and allows browser CORS from `http://localhost:4200`, including `PATCH` with `Authorization`/`Content-Type` headers. The Angular API base remains `http://localhost:8085`.

The shared Keycloak realm provides the `user` and `admin` realm roles, mapped by `KeycloakJwtAuthenticationConverter` to `ROLE_USER`/`ROLE_ADMIN`.

Alert subscriptions are persisted per owned rule. Application delivery is enabled by default, including for existing rules, and disabling it prevents forecast/AQI alert rows from being created. Other event notifications (favorites and irrigation) are not controlled by rule subscriptions. COURRIEL sends forecast, AQI and UV rule alerts through the configured SMTP relay; the shared Compose setup uses Mailpit to capture them locally. Deleting a rule removes its subscriptions. Notification updates require Actualiser; no push delivery is implemented.

## Database compatibility

Flyway migration `V1__allow_weather_alert_notification_types.sql` updates the notification type check constraint in place and keeps existing notification rows. `V2__store_alert_email_recipient.sql` adds a nullable email address to subscriptions without changing existing rows. Hibernate adds the nullable `active` field to existing subscription tables; a null value is interpreted as active for backward compatibility. Existing COURRIEL subscriptions need to be toggled off and on once to capture the account email. Keep `uk_notification_utilisateur_type_reference` on `utilisateur_id`, `type`, `reference_id`.

## Event identity and limitations

All consumers use exchange `skycast.events`. Favorite notifications use `favoriteId` as reference. Reserve events use parcel ID, business date and `occurredAt`. Restriction events use `restrictionId` and `occurredAt`, separately per recipient. Balance events use parcel ID, business date and `occurredAt`. Producer retries must preserve these occurrence values; a new timestamp is a new occurrence.

Bounded listener retries and a dead-letter queue are configured. Broker policies provide seven-day retention and a 100 MB ready-message payload limit. In Docker Compose, the `rabbitmq-policies` one-shot service (started by the `ms5` profile) installs the `ms5-notifications-dlx` and `ms5-dlq-retention` policies automatically before MS5 starts. Reproduce the policies on other brokers; see `RABBITMQ_EVENTS.md`. Database-outage retry recovery is untested. This is idempotent notification storage, not an exactly-once delivery guarantee.

## Verification

`./mvnw test` runs the automated tests against an in-memory H2 database with external clients disabled; no running PostgreSQL, RabbitMQ, Eureka or Keycloak is required. Automated tests cover context startup, subscription defaults, email message construction and forecast-event binding.

The milestone was also manually exercised with two users: JWT authentication, role denial/restoration, rule ownership, notification ownership and reading, duplicate event delivery, Favorite notifications, low-reserve notifications and multi-recipient restrictions. No broad automated endpoint coverage is claimed.

## Courriels d'alerte en développement

Dans la stack Docker Compose partagée, MS5 envoie les alertes souscrites au service Mailpit local. Mailpit capture les courriels pour les tests : ils ne sont pas remis à de vraies boîtes de réception.

- Interface de consultation : `http://localhost:8025`
- SMTP utilisé par MS5 dans Docker : `mailpit:1025`
- Pour tester MS5 lancé hors Docker, définir `MAIL_HOST=localhost`, `MAIL_PORT=1025` et `MAIL_ENABLED=true`.
- L'activation du canal `COURRIEL` prend l'adresse `email` du jeton Keycloak et la conserve sur l'abonnement.
- Pour utiliser SendGrid, créer une clé API limitée à l'envoi de courriels (`Mail Send`) et vérifier l'adresse expéditeur dans SendGrid. Pour un usage en production, authentifier le domaine expéditeur.
- Dans le `.env` local, remplacer les paramètres Mailpit par `MAIL_HOST=smtp.sendgrid.net`, `MAIL_PORT=587`, `MAIL_USERNAME=apikey`, `MAIL_PASSWORD=<clé API SendGrid>`, `MAIL_SMTP_AUTH=true` et `MAIL_SMTP_STARTTLS=true`. `MAIL_FROM` doit être l'adresse expéditeur vérifiée.
- La vraie clé reste uniquement dans le `.env` local : ne pas l'ajouter à `.env.example`, au code ou à Git. Après modification du `.env`, recréer MS5 avec `docker compose up -d --build ms5-notifications` pour appliquer les variables.
- Pour revenir au test local, remettre `MAIL_HOST=mailpit`, `MAIL_PORT=1025`, un expéditeur local, et désactiver SMTP AUTH et STARTTLS.
