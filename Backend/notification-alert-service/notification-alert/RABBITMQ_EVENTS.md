# Notifications and Alerts - RabbitMQ events

## Transport and ownership

Eureka: `notification-alert-service`. Exchange: `skycast.events` (topic, durable, auto-delete false). Messages: JSON UTF-8 with property `content_type=application/json`. Event classes ignore unknown fields; converter: JacksonJsonMessageConverter.

Each service owns its queues. Notifications instances compete on their own queues. Credentials come from DB_PASSWORD and RABBITMQ_PASSWORD environment variables. Never commit passwords or tokens. Event userId values are recipients' real Keycloak subjects, not HTTP tokens.

## Implemented event flows

| Event | Producer | Own queue | Type | Reference |
|---|---|---|---|---|
| favorite.added | Favorites | ms5.favorite-added.queue | FAVORI_AJOUTE | favoriteId |
| location.deleted | MS1 Location | ms5.location-deleted.queue | N/A (cleanup) | cityId |
| air-quality.updated | Air Quality & UV | ms5.air-quality-updated.queue | ALERTE_AQI / ALERTE_UV | eventId + rule ID |
| previsions.actualisees | Forecast | ms5.previsions-actualisees.queue | ALERTE_TEMPERATURE / ALERTE_PROBABILITE_PLUIE | snapshot + rule ID |
| alert.issued | MS5 | MS1 owns `location.alerts.issued` | Public city alert becomes active | stable `alertId` |
| alert.cancelled | MS5 | MS1 owns `location.alerts.cancelled` | Public city alert is no longer active | same `alertId` as issue |
| irrigation.reserve.low | Irrigation | ms5.irrigation.reserve.low.queue | RESERVE_EAU_BASSE | reserve:parcelleId:date:occurredAt |
| irrigation.restriction.published | Irrigation | ms5.irrigation.restriction.queue | RESTRICTION_IRRIGATION | restriction:restrictionId:occurredAt |
| irrigation.bilan.computed | Irrigation | ms5.irrigation.bilan.queue | BILAN_IRRIGATION_CALCULE | bilan:parcelleId:date:occurredAt |

MS5 owns and declares only its inbound queues. For `alert.issued` and `alert.cancelled`, the receiving queues belong to MS1; MS5 only publishes to the existing exchange.

Balance consumption is optional. Irrigation queue names follow its detailed brochure and differ from some earlier common-contract examples; exchange and routing keys remain unchanged.

## Payloads

- favorite.added: favoriteId, userId, cityId (positive Long), cityName, country (optional), occurredAt (Instant). Creates a confirmation, not automatic weather-alert activation.
- location.deleted: cityId (positive Long), numeric city ID as text villeId, cityName and occurredAt (Instant). MS5 deletes the alert rules for that city (cascade removes their subscriptions) and its public alert state. Cleanup is idempotent; messages without a positive cityId or numeric villeId are rejected without requeue.
- air-quality.updated: eventId, localisationId, observeLe, and nullable usAqi, pm25, pm10, uvIndex measurements. MS5 evaluates active AQI/UV rules and creates one in-app alert per rule when its threshold transitions to satisfied, with timed reminders. Application channel subscriptions can suppress these in-app records; `COURRIEL` sends forecast, AQI and UV rule alerts through the configured SMTP relay.
- previsions.actualisees: villeId (MS1 numeric ID as text), optional cityName, synchroniseLe (Instant ISO-8601 UTC, as published by MS3), nombrePrevisionsHoraires, nombrePrevisionsQuotidiennes and occurredAt. MS5 obtains the hourly forecast snapshot from the configured `forecast-fixtures` or `forecast-rest` provider, then evaluates active temperature and rain-probability rules. Application channel subscriptions can suppress these in-app records. The forecast consumer and queue are active only under one of those two profiles; Docker Compose defaults to `local,forecast-rest` and allows `MS5_SPRING_PROFILES_ACTIVE=local,forecast-fixtures`.
- Public city alerts use the same hourly forecast snapshot. Current demo criteria: daily maximum temperature at least 40 °C for 2 consecutive forecast days (`HEATWAVE`), or hourly rain probability at least 80% in the next 24 hours (`RAIN_PROBABILITY_HIGH`). The current Forecast contract has no precipitation amount or wind-gust value, so this implementation does not label rain as heavy and does not emit wind alerts. MS5 publishes transitions only to the existing `skycast.events` exchange with `alert.issued` / `alert.cancelled`; MS1 owns the receiving queues. State and stable `alertId` are stored in MS5 PostgreSQL; failed RabbitMQ publishes are retried on a later forecast update.
- `alert.issued` (MS5 -> MS1): `alertId`, numeric `cityId`, same numeric ID as text `villeId`, optional `cityName`, `alertType`, `severity`, `title`, `message`, and `occurredAt`.
- `alert.cancelled` (MS5 -> MS1): same `alertId`, `cityId`, `villeId`, `reason`, and `occurredAt`.
- irrigation.reserve.low: userId, parcelleId (positive Long), nomParcelle, reserveMm, seuilMm (nonnegative decimals), tauxRemplissage (integer 0-100), date (LocalDate), occurredAt (Instant). Irrigation detects the low reserve; Notifications formats the supplied values.
- irrigation.restriction.published: restrictionId (positive Long), villeId, villeNom, dateDebut, dateFin (LocalDate, ordered), motif, userIds (list), occurredAt (Instant). Validate all IDs, deduplicate recipients and save one notification per user. Empty recipients are valid. Recipient selection belongs to Irrigation.
- irrigation.bilan.computed: parcelleId, userId, villeId, villeNom, culture, date, et0Mm, pluieMm, etcMm, irrigationMm, reserveMm, tauxRemplissage, occurredAt. Required measurements are nonnegative decimals and the percentage is 0-100. Notifications does not calculate the balance.

Required strings are nonblank. Additional fields are tolerated. City identifiers should be MS1 numeric IDs, encoded as text where applicable. Each restriction recipient commits independently; replay can finish a partially processed event without duplicating previously saved rows.

## Idempotency

PostgreSQL constraint uk_notification_utilisateur_type_reference covers utilisateur_id, type and reference_id. A concurrent duplicate rolls back its failed transaction before reading the existing row in a new transaction. Producer retries must preserve occurrence fields, particularly occurredAt; a new timestamp is a new occurrence. No common eventId is defined. This is storage idempotency, not exactly-once delivery.

## Processing retries

Simple-listener retry is enabled, stateless, max-retries=2, initial-interval=2s, multiplier=2, max-interval=10s, default-requeue-rejected=false. For failures handled by retry advice: initial attempt plus two retries, with 2s and 4s delays; processing/connection timeout durations are additional. Fatal conversion/rejection paths can bypass retries. No transient-only exception classification exists.

RejectAndDontRequeueRecoverer rejects exhausted failures; RabbitMQ policy routes them to the DLQ. Broker reconnection is separate from message processing retry.

## Dead-letter topology and broker policies

DeadLetterRabbitMQConfig declares durable direct exchange ms5.dead-letter.exchange, durable queue ms5.dead-letter.queue and binding key failed. No automatic DLQ consumer or replay loop exists.

Standard queue policy on virtual host `/`, name `ms5-notifications-dlx`, priority 10:

```text
^ms5\.(favorite-added|air-quality-updated|previsions-actualisees|location-deleted|irrigation\.reserve\.low|irrigation\.restriction|irrigation\.bilan)\.queue$
```

```json
{"dead-letter-exchange":"ms5.dead-letter.exchange","dead-letter-routing-key":"failed"}
```

Standard queue policy on virtual host `/`, name `ms5-dlq-retention`, priority 20:

```text
^ms5\.dead-letter\.queue$
```

```json
{"message-ttl":604800000,"max-length-bytes":100000000,"overflow":"drop-head"}
```

Messages expire after seven days in the DLQ. Ready-message payload is capped at 100 MB, not total broker disk usage. Oldest messages are discarded on overflow. The DLQ has no further dead-letter destination. Policies must be reproduced on another broker; Java does not install them. In Docker Compose, the `ms5` profile runs the `rabbitmq-policies` service (`docker/rabbitmq/install-ms5-policies.sh`) which installs both policies idempotently before `ms5-notifications` starts.

## Inspection and recovery

Inspect ms5.dead-letter.queue with requeue enabled to preserve the message. x-death identifies source queue/exchange/reason. Its count is dead-letter occurrences, not processing retries. Fix invalid producer data or the service failure before replay; republish to skycast.events with the original routing key and stable occurrence identity, verify success, then remove the retained failed copy if appropriate. Do not replay unchanged invalid messages or publish replay events to the DLQ itself.

Classic dead-letter routing is not an absolute no-loss guarantee during broker failure. Durable resources alone do not guarantee message persistence.

## Pending and legacy scope

Producers in the integrated stack: `Backend/air-quality-uv-service` (MS6) publishes `air-quality.updated`, `Backend/forecast-service` (MS3) publishes `previsions.actualisees`, `favorite.added` is produced by MS4 and all `irrigation.*` events by MS2. MS5 publishes `alert.issued` and `alert.cancelled` for MS1.

Not implemented: notification.processed response, automatic alert activation on Favorites, in-app browser push and SMS. Per-rule email delivery is implemented through SMTP (`COURRIEL`); Docker Compose uses Mailpit for local capture. Do not declare other services' response queues.

notifications.meteo.actuelle remains a legacy logging exercise, excluded from DLQ policy. Notifications are saved to PostgreSQL and retrieved through JWT-protected HTTP; Angular refreshes via Actualiser or after marking as read. HTTP ownership checks remain independent of AMQP producer authentication.

## Verification

Manually verified: Favorites, low reserve, multi-user restrictions, duplicate delivery, Angular retrieval/reading, user isolation and invalid-message DLQ routing with x-death metadata. Database-outage retry recovery/exhaustion was not tested. Retention and size policies were inspected, not expiry/load-tested. No broad automated-test or exactly-once claim is made.
