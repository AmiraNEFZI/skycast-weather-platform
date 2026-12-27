# Notifications and alerts

Spring Boot service registered in Eureka as `notification-alert-service`.

## Implemented

- Alert-rule CRUD owned by the authenticated Keycloak subject.
- Keycloak JWT validation and `user`/`admin` role checks.
- Personal notification list, unread count and mark-as-read operations.
- RabbitMQ consumers for `favorite.added`, `irrigation.reserve.low`, `irrigation.restriction.published` and optional `irrigation.bilan.computed`.
- PostgreSQL uniqueness on recipient, notification type and reference; duplicate creation handles concurrent insertions.
- Angular notification list and reading actions via the shared Gateway.

Weather-rule evaluation, Location deletion processing, automatic Favorites alert activation and email delivery are not implemented by this milestone.

## Local setup

Start PostgreSQL, RabbitMQ, Keycloak and Eureka. Activate Spring profile `local` to expose the existing rule CRUD and instance diagnostics. Default HTTP port is 8095; another instance can use `-Dserver.port=8096`.

Set these variables in your local run configuration, never in Git:

- `DB_PASSWORD`: PostgreSQL password.
- `RABBITMQ_PASSWORD`: RabbitMQ password.

Current local endpoints in application.properties:

- PostgreSQL: localhost:5435 / notifications_db, user skycast.
- RabbitMQ: localhost:5672, user skycast, virtual host `/`.
- Eureka: http://localhost:8761/eureka/.
- JWT issuer: http://localhost:8080/realms/SkyCast.

Use recipients' real Keycloak subject IDs in test events. No credentials, user records or tokens are included.

## HTTP API

All business operations require a valid Bearer token with realm role user or admin. Ownership is always enforced, including for admins.

| Method | Path | Purpose |
|---|---|---|
| GET | /api/notifications | Current user's notifications, newest first |
| GET | /api/notifications/non-lues/count | Unread count, returned as nombre |
| GET | /api/notifications/{id} | Current user's notification |
| PATCH | /api/notifications/{id}/lecture | Mark owned notification as read |
| POST / GET | /api/alertes/regles | Create / list owned rules |
| GET / PUT / DELETE | /api/alertes/regles/{id} | Read / replace / delete owned rule |
| PATCH | /api/alertes/regles/{id}/activation?active=false | Change rule activation |
| GET | /api/alertes/abonnements | List the current user's rule-channel subscriptions |
| POST | /api/alertes/regles/{regleId}/abonnements?canal=APPLICATION\|COURRIEL | Subscribe an owned rule to a channel |
| DELETE | /api/alertes/abonnements/{id} | Remove an owned subscription |

## Gateway integration handoff

This commit does not modify the team's shared Gateway or Keycloak.

The integrator must route `/api/notifications/**` and `/api/alertes/**` to `lb://notification-alert-service`, preserve the Authorization header and permit browser CORS from `http://localhost:4200`, including GET and PATCH with Authorization/Content-Type headers. The Angular API base remains `http://localhost:8085`.

Frontend files changed by this milestone are exclusively under `Frontend/src/app/features/alerts/`. Alert-rule listing, creation, editing, activation and deletion use the MS5 API. Notification retrieval, unread count and mark-as-read also use the MS5 API. Subscription channel preferences are persisted per owned rule. Deleting a rule removes its subscriptions. Email delivery is not configured; saving a COURRIEL subscription records a preference and does not send an email. Notification updates require Actualiser; no push delivery is implemented.

## Database compatibility

Fresh schema creation uses the enum values in TypeNotification. For an existing database, inspect and update the notifications_type_check constraint to allow FAVORI_AJOUTE, RESERVE_EAU_BASSE, RESTRICTION_IRRIGATION and BILAN_IRRIGATION_CALCULE. Hibernate ddl-auto=update does not reliably replace an existing enum CHECK constraint. Retain uk_notification_utilisateur_type_reference on utilisateur_id, type, reference_id.

## Event identity and limitations

All consumers use exchange skycast.events. Favorite notifications use favoriteId as reference. Reserve events use parcel ID, business date and occurredAt. Restriction events use restrictionId and occurredAt, separately per recipient. Balance events use parcel ID, business date and occurredAt. Producer retries must preserve these occurrence values; a new timestamp is a new occurrence.

Bounded listener retries and a dead-letter queue are configured. Broker policies provide seven-day retention and a 100 MB ready-message payload limit; reproduce the policies on other brokers. See RABBITMQ_EVENTS.md. Database-outage retry recovery is untested. This is idempotent notification storage, not an exactly-once delivery guarantee.

## Verification

The milestone was manually exercised with two users: JWT authentication, role denial/restoration, rule ownership, notification ownership and reading, duplicate event delivery, Favorite notifications, low-reserve notifications and multi-recipient restrictions. The generated contextLoads test requires running dependencies and environment variables; no broad automated coverage is claimed.
