# Événements RabbitMQ — MS4 ↔ MS5, MS1 → MS4

Contrat d'échange entre **MS4 (Favorites & Preferences)** et **MS5 (Notification & Alert)**.

- Exchange commun : `skycast.events` (type **topic**, durable)
- Format des messages : **JSON** (`content_type: application/json`)
- Chaque service déclare **sa propre queue** (celle qu'il consomme).

```
MS4 ──(favorite.added)──► [skycast.events] ──► queue de MS5 ──► MS5
MS5 ──(alert.created)───► [skycast.events] ──► ms4.alert-created.queue ──► MS4
MS1 ──(location.deleted)► [skycast.events] ──► ms4.location-deleted.queue ──► MS4
```

## 1. `favorite.added` — publié par MS4, à consommer par MS5

Envoyé quand un utilisateur ajoute une ville favorite.

| Champ | Type | Exemple |
|-------|------|---------|
| favoriteId | String | `"675e1a..."` |
| userId | String | `"a1b2c3..."` (sub Keycloak) |
| cityId | Long | `1` |
| cityName | String | `"Tunis"` |
| country | String | `"TN"` |
| occurredAt | Instant (ISO-8601) | `"2026-12-14T20:14:41Z"` |

**À faire côté MS5 :** déclarer une queue (ex. `ms5.favorite-added.queue`), la lier à `skycast.events` avec la routing key `favorite.added`, puis l'écouter avec `@RabbitListener`.

## 2. `alert.created` — publié par MS5, consommé par MS4

Envoyé par MS5 après avoir créé une alerte pour la ville favorite.

| Champ | Type | Exemple |
|-------|------|---------|
| alertId | String | `"70f08e5f-..."` |
| favoriteId | String | **le même que dans `favorite.added`** |
| userId | String | `"a1b2c3..."` |
| cityName | String | `"Tunis"` |
| alertType | String | `"SEVERE_WEATHER"` |
| message | String | `"Alerte météo activée pour Tunis"` |
| createdAt | Instant (ISO-8601) | `"2026-12-14T20:14:41Z"` |

**À faire côté MS5 :** `rabbitTemplate.convertAndSend("skycast.events", "alert.created", event)`.

**Ce que fait MS4 en le recevant :** il met le favori `favoriteId` à `alertsEnabled = true` et enregistre `alertId`.

## 3. `location.deleted` — publié par MS1, consommé par MS4

Envoyé par MS1 quand un admin supprime une ville (contrat : `Backend/location-service/MS1_CONSUMER_CONTRACT.md`).

| Champ | Type | Exemple |
|-------|------|---------|
| cityId | Long | `6` |
| villeId | String | `"6"` |
| cityName | String | `"Sfax"` |
| occurredAt | Instant (ISO-8601) | `"2026-12-19T21:58:12Z"` |

**Ce que fait MS4 en le recevant :** il supprime les favoris de cette ville chez tous les utilisateurs (positions et favori par défaut recalculés) et vide `defaultCityId` dans les préférences.

## Configuration utile côté MS5

Utiliser le même convertisseur JSON que MS4 (Spring AMQP 4 / Spring Boot 4) :

```java
@Bean
public MessageConverter jsonMessageConverter() {
    return new JacksonJsonMessageConverter();
}
```
