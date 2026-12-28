# Événements RabbitMQ — MS4 ↔ MS5, MS1 → MS4

Contrat d'échange entre **MS4 (Favorites & Preferences)**, **MS5 (Notification & Alert)** et **MS1 (Location)**.

- Exchange commun : `skycast.events` (type **topic**, durable, `autoDelete=false`)
- Format des messages : **JSON** (`content_type: application/json`, `occurredAt` ISO-8601)
- Chaque service déclare **sa propre queue** (celle qu'il consomme).
- Les consommateurs utilisent `@JsonIgnoreProperties(ignoreUnknown = true)` et le convertisseur `JacksonJsonMessageConverter` en mode `INFERRED` (jamais `__TypeId__` de l'émetteur).
- `spring.rabbitmq.listener.simple.default-requeue-rejected=false` évite les boucles de redelivery.

```
MS4 ──(favorite.added)──►  [skycast.events] ──► ms5.favorite-added.queue     ──► MS5
MS5 ──(alert.issued)────►  [skycast.events] ──► ms4.alert-created.queue      ──► MS4
MS1 ──(location.deleted)─► [skycast.events] ──► ms4.location-deleted.queue   ──► MS4
```

## 1. `favorite.added` — publié par MS4, consommé par MS5

Envoyé quand un utilisateur ajoute une ville favorite.

| Champ | Type | Exemple |
|-------|------|---------|
| favoriteId | String | `"675e1a..."` |
| userId | String | `"a1b2c3..."` (sub Keycloak) |
| cityId | Long | `1` |
| cityName | String | `"Tunis"` |
| country | String | `"TN"` |
| occurredAt | Instant (ISO-8601) | `"2026-12-14T20:14:41Z"` |

MS5 consomme cet événement sur `ms5.favorite-added.queue`.

## 2. `alert.issued` — publié par MS5, consommé par MS4

Envoyé par MS5 après émission d'une alerte publique pour une ville (queue MS4 : `ms4.alert-created.queue`).

| Champ | Type | Exemple |
|-------|------|---------|
| alertId | Long | `1` |
| cityId | Long | `1` (identifiant MS1) |
| villeId | String | `"1"` |
| cityName | String | `"Tunis"` |
| alertType | String | `"RAIN_PROBABILITY_HIGH"` |
| severity | String | `"MEDIUM"` |
| title | String | `"..."` |
| message | String | `"..."` |
| occurredAt | Instant (ISO-8601) | `"2026-12-14T20:14:41Z"` |

**Ce que fait MS4 en le recevant :** il met à `alertsEnabled = true` et enregistre `alertId` sur tous les favoris de `cityId` (avec repli sur `villeId` si `cityId` est absent).

## 3. `location.deleted` — publié par MS1, consommé par MS4

Envoyé par MS1 quand un admin supprime une ville (contrat : `Backend/location-service/MS1_CONSUMER_CONTRACT.md`).

| Champ | Type | Exemple |
|-------|------|---------|
| cityId | Long | `6` |
| villeId | String | `"6"` |
| cityName | String | `"Sfax"` |
| occurredAt | Instant (ISO-8601) | `"2026-12-19T21:58:12Z"` |

**Ce que fait MS4 en le recevant :** il supprime les favoris de cette ville chez tous les utilisateurs (positions et favori par défaut recalculés) et vide `defaultCityId` dans les préférences.

## Configuration du convertisseur (Spring AMQP 4 / Spring Boot 4)

Utiliser le même convertisseur que MS4/MS5 pour ignorer les en-têtes de type de l'émetteur :

```java
@Bean
public MessageConverter jsonMessageConverter() {
    var converter = new JacksonJsonMessageConverter();
    converter.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
    converter.setAlwaysConvertToInferredType(true);
    return converter;
}
```
