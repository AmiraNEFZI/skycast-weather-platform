# Événements RabbitMQ — MS1 (Location & Geocoding)

Contrat d'échange de **MS1** avec les autres microservices SkyCast, conforme au contrat commun de
l'équipe (§1 à §4 et règles §3).

- Exchange commun : `skycast.events` (type **topic**, `durable=true`, `autoDelete=false`)
- Format des messages : **JSON** (`content_type: application/json`), champs à plat
- Chaque service déclare **sa propre queue** et la lie à `skycast.events` avec la routing key voulue
- Identifiant de ville : l'`id` numérique de MS1 (`cities.id`). Dans tous les événements :
  `cityId` (`Long`) **et** `villeId` (même valeur en texte, ex. `"6"`), plus le nom quand il est connu

```
MS1 ──(location.deleted)─────► [skycast.events] ──► queues MS2 / MS3 / MS4 / MS5 / MS7
MS1 ──(location.city.stored)─► [skycast.events] ──► queues optionnelles (ex. MS3, MS5, MS7)
MS5 ──(notification.processed)► [skycast.events] ──► location.notifications ──► MS1
MS5 ──(alert.issued / alert.cancelled)► [skycast.events] ──► location.alerts.* ──► MS1
MS2 ──(irrigation.restriction.*)─────► [skycast.events] ──► location.restrictions.* ──► MS1
```

> Côté REST, l'API MS1 existante est conservée telle quelle (`id` numérique, `villeId` slug
> legacy, `name`, ...). Dans les événements ci-dessous, `villeId` est toujours l'identifiant
> numérique écrit en texte (ex. `"6"`) et `cityName` correspond au `name` de l'API REST.

## 1. Événements publiés par MS1

| Routing key | Classe Java MS1 | Quand |
|---|---|---|
| `location.deleted` | `LocationDeletedEvent` | Suppression d'une ville par un admin |
| `location.city.stored` | `CityStoredEvent` | Création / modification admin ou import Open-Meteo |

Les deux événements sont publiés **après le commit** de la transaction
(`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`). Si RabbitMQ est éteint,
l'opération en base reste validée, la requête HTTP réussit et MS1 journalise un `WARN`
(`Could not publish <routingKey> event for cityId=...`) : le producteur ne fait jamais échouer son
traitement métier (§3 règle 7).

### `location.deleted`

```json
{
  "cityId": 6,
  "villeId": "6",
  "cityName": "Sfax",
  "occurredAt": "2026-12-19T21:58:12.574863900Z"
}
```

| Champ | Type | Exemple | Usage |
|---|---|---|---|
| `cityId` | Long (BIGINT) | `6` | **MS4** : supprimer les favoris où `locationId = cityId`, vider `defaultLocationId` |
| `villeId` | String | `"6"` | **MS2 / MS3 / MS4 / MS5 / MS7** : même valeur que `cityId` en texte |
| `cityName` | String | `"Sfax"` | nom au moment de la suppression |
| `occurredAt` | Instant (ISO-8601 UTC) | `"2026-12-19T21:58:12.574863900Z"` | date/heure de la suppression |

### `location.city.stored`

```json
{
  "cityId": 6,
  "villeId": "6",
  "cityName": "Sfax",
  "occurredAt": "2026-12-19T21:58:12.574863900Z",
  "openMeteoId": null,
  "name": "Sfax",
  "countryCode": "TN",
  "timezone": "Africa/Tunis",
  "latitude": 34.740600,
  "longitude": 10.760300
}
```

| Champ | Type | Notes |
|---|---|---|
| `cityId` | Long (BIGINT) | id projet |
| `villeId` | String | même valeur que `cityId` en texte |
| `cityName` | String | nom de la ville (champ contrat) |
| `occurredAt` | Instant (ISO-8601 UTC) | date/heure de création / mise à jour |
| `openMeteoId` | Long ou `null` | id externe Open-Meteo si connu |
| `name` | String | **alias historique** de `cityName`, conservé pour compatibilité (champ additif) |
| `countryCode` | String(2) ou `null` | code ISO alpha-2 |
| `timezone` | String | fuseau IANA |
| `latitude` / `longitude` | BigDecimal | degrés décimaux |

Utile pour tenir à jour un référentiel local ou un cache. Les champs `cityId`, `villeId`,
`cityName` et `occurredAt` sont obligatoires dans le contrat ; les champs supplémentaires sont
additifs (on peut en ajouter, jamais en retirer ni les renommer — §3 règle 4).

## 2. Événement consommé par MS1

### `notification.processed` — publié par MS5

MS1 consomme la réponse de MS5 sur **sa propre queue durable** `location.notifications`, liée à
`skycast.events` avec la routing key `notification.processed`. Aucun autre service ne doit déclarer
cette queue.

```json
{
  "cityId": 6,
  "villeId": "6",
  "status": "processed",
  "occurredAt": "2026-12-19T23:00:00Z"
}
```

| Champ | Type | Notes |
|---|---|---|
| `cityId` | Long | id de la ville supprimée |
| `villeId` | String | même valeur que `cityId` en texte |
| `status` | String | statut du traitement côté MS5 (ex. `"processed"`) |
| `occurredAt` | Instant (ISO-8601 UTC) | date/heure du traitement |

Côté MS1 :

- DTO `NotificationProcessedEvent` annoté `@JsonIgnoreProperties(ignoreUnknown = true)` : les champs
  inconnus sont ignorés et la désérialisation utilise le type du listener, jamais le nom de classe
  Java de l'émetteur (§3 règle 5).
- Traitement actuel : journalisation seule (`NotificationReplyListener`), donc **idempotent** si le
  message est livré deux fois (§3 règle 8).
- `spring.rabbitmq.listener.simple.default-requeue-rejected=false` et
  `factory.setDefaultRequeueRejected(false)` dans `RabbitMQConfig` : un message invalide est rejeté
  sans être remis en boucle dans la queue (§3 règle 6).

### `alert.issued` / `alert.cancelled` — publiés par MS5 (modèle de lecture des alertes)

MS5 publie les alertes de ville sur `skycast.events`. MS1 crée **ses propres queues durables** :
`location.alerts.issued` (binding `alert.issued`) et `location.alerts.cancelled`
(binding `alert.cancelled`). Aucun autre service ne doit déclarer ces queues.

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

| Champ | Type | `issued` | `cancelled` | Notes |
|---|---|---|---|---|
| `alertId` | Long | obligatoire | obligatoire | identifiant MS5, clé d'idempotence dans MS1 |
| `cityId` | Long | oui* | oui* | id numérique de la ville MS1 |
| `villeId` | String | oui* | oui* | même valeur que `cityId` en texte (`"6"`) |
| `cityName` | String | optionnel | - | informatif ; MS1 utilise son propre nom de ville |
| `alertType` | String | obligatoire | - | ex. `HEATWAVE`, `STORM`, `HEAVY_RAIN` |
| `severity` | String | obligatoire | - | ex. `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `title` / `message` | String | optionnels | - | affichage / détail |
| `reason` | String | - | optionnel | motif de levée |
| `occurredAt` | Instant (ISO-8601 UTC) | obligatoire | obligatoire | date/heure de l'événement |

\* `cityId` et/ou `villeId` numérique (même valeur) ; un `villeId` non numérique (ancien slug REST
MS1) n'est accepté qu'en secours si `cityId` est absent. Les champs inconnus sont ignorés.

Côté MS1 (`CityAlertListener` → `CityAlertService`, DTO `AlertIssuedEvent` /
`AlertCancelledEvent`) :

- **Stockage** : table `city_alerts` (migration Flyway `V4__create_city_alerts.sql`), clé primaire
  `alert_id` (id MS5), FK `city_id → cities(id) ON DELETE CASCADE`.
- **Idempotence / ordre** : upsert par `alertId` ; un événement dont `occurredAt` est antérieur à
  l'état stocké est ignoré ; un `alert.cancelled` reçu avant l'issue stocke une annulation
  (tombeau) pour bloquer un `alert.issued` plus ancien rejoué.
- **Rejet** : message invalide (champs obligatoires manquants, incohérence
  `cityId`/`villeId`, ville inconnue) → exception → rejeté sans requeue
  (`default-requeue-rejected=false`).
- **Lecture** : `GET /cities/{cityId}/alerts` (public, sans token) renvoie les alertes `ACTIVE`
  de la ville, de la plus récente à la plus ancienne ; `404` si la ville n'existe pas dans MS1.

Contrat détaillé côté producteur MS5 (code + procédure de test) :
[`MS5_ALERTS_TO_MS1_CONTRACT.md`](MS5_ALERTS_TO_MS1_CONTRACT.md).

### `irrigation.restriction.published` / `.updated` / `.deleted` — publiés par MS2

MS2 publie le cycle de vie de ses restrictions d'eau sur `skycast.events`. MS1 maintient une
**projection locale en lecture seule** (table `city_restrictions`, migration Flyway
`V6__create_city_restrictions.sql`), exposée via `GET /cities/{cityId}/restrictions` et
`GET /restrictions`. MS1 crée **ses propres queues durables**, une par routing key :
`location.restrictions.published`, `location.restrictions.updated` et
`location.restrictions.deleted`.

```json
// routing key: irrigation.restriction.published (ou irrigation.restriction.updated)
{
  "restrictionId": 42,
  "villeId": "6",
  "villeNom": "Sfax",
  "dateDebut": "2026-12-30",
  "dateFin": "2027-01-15",
  "motif": "Sécheresse",
  "userIds": ["user1"],
  "occurredAt": "2026-12-29T10:00:00Z"
}
```

```json
// routing key: irrigation.restriction.deleted
{
  "restrictionId": 42,
  "villeId": "6",
  "occurredAt": "2026-12-29T18:00:00Z"
}
```

| Champ | Type | `published` / `updated` | `deleted` | Notes |
|---|---|---|---|---|
| `restrictionId` | Long | obligatoire | obligatoire | identifiant MS2, clé de la projection MS1 |
| `villeId` | String | obligatoire | obligatoire (tombeau) | `cities.id` de MS1 en texte (`"6"`) ; ancien slug accepté en secours |
| `villeNom` | String | optionnel | — | informatif, ignoré par MS1 |
| `dateDebut` / `dateFin` | LocalDate | obligatoires | — | `dateFin >= dateDebut` |
| `motif` | String | obligatoire (≤ 200 car.) | — | motif de la restriction |
| `userIds` | List\<String\> | optionnel | — | ignoré par MS1 (utilisé par MS5) |
| `occurredAt` | Instant (ISO-8601 UTC) | obligatoire | obligatoire | ordonnancement des événements |

Côté MS1 (`CityRestrictionListener` → `CityRestrictionService`, DTO
`RestrictionPublishedEvent` / `RestrictionDeletedEvent` avec
`@JsonIgnoreProperties(ignoreUnknown = true)` et converter `INFERRED`) :

- **Idempotence / ordre** : upsert par `restrictionId`, événement antérieur à `occurredAt`
  stocké ignoré ; une suppression reçue avant la création crée un tombeau qui bloque un rejeu
  tardif de `published`/`updated`.
- **Rejet** : champ obligatoire manquant, date invalide, ville inconnue ou incohérence de ville →
  exception → rejeté sans requeue (`default-requeue-rejected=false`).

## 3. Configuration RabbitMQ de MS1

```java
public static final String EXCHANGE = "skycast.events";
public static final String CITY_STORED_ROUTING_KEY = "location.city.stored";
public static final String LOCATION_DELETED_ROUTING_KEY = "location.deleted";
public static final String NOTIFICATION_PROCESSED_ROUTING_KEY = "notification.processed";
public static final String LOCATION_NOTIFICATIONS_QUEUE = "location.notifications";
public static final String ALERT_ISSUED_ROUTING_KEY = "alert.issued";
public static final String ALERT_CANCELLED_ROUTING_KEY = "alert.cancelled";
public static final String LOCATION_ALERT_ISSUED_QUEUE = "location.alerts.issued";
public static final String LOCATION_ALERT_CANCELLED_QUEUE = "location.alerts.cancelled";

// MS2 -> MS1 : projection des restrictions d'irrigation
public static final String RESTRICTION_PUBLISHED_ROUTING_KEY = "irrigation.restriction.published";
public static final String RESTRICTION_UPDATED_ROUTING_KEY = "irrigation.restriction.updated";
public static final String RESTRICTION_DELETED_ROUTING_KEY = "irrigation.restriction.deleted";
public static final String LOCATION_RESTRICTIONS_PUBLISHED_QUEUE = "location.restrictions.published";
public static final String LOCATION_RESTRICTIONS_UPDATED_QUEUE = "location.restrictions.updated";
public static final String LOCATION_RESTRICTIONS_DELETED_QUEUE = "location.restrictions.deleted";

@Bean
public TopicExchange skycastExchange() {
    return new TopicExchange(EXCHANGE, true, false); // arguments identiques dans tous les services
}

@Bean
public Queue locationNotificationsQueue() {
    return QueueBuilder.durable(LOCATION_NOTIFICATIONS_QUEUE).build();
}

@Bean
public Binding locationNotificationsBinding(Queue q, TopicExchange ex) {
    return BindingBuilder.bind(q).to(ex).with(NOTIFICATION_PROCESSED_ROUTING_KEY);
}

// MS5 -> MS1 : alertes de ville (une queue durable par type d'événement, comme les autres services)
@Bean
public Queue locationAlertIssuedQueue() {
    return QueueBuilder.durable(LOCATION_ALERT_ISSUED_QUEUE).build();
}

@Bean
public Binding locationAlertIssuedBinding(Queue q, TopicExchange ex) {
    return BindingBuilder.bind(q).to(ex).with(ALERT_ISSUED_ROUTING_KEY);
}

@Bean
public Queue locationAlertCancelledQueue() {
    return QueueBuilder.durable(LOCATION_ALERT_CANCELLED_QUEUE).build();
}

@Bean
public Binding locationAlertCancelledBinding(Queue q, TopicExchange ex) {
    return BindingBuilder.bind(q).to(ex).with(ALERT_CANCELLED_ROUTING_KEY);
}
```

Configuration locale (`application.properties`, aucun secret dans Git) :

```properties
spring.rabbitmq.host=${RABBITMQ_HOST:localhost}
spring.rabbitmq.port=${RABBITMQ_PORT:5672}
spring.rabbitmq.username=${RABBITMQ_USERNAME:guest}
spring.rabbitmq.password=${RABBITMQ_PASSWORD:guest}
spring.rabbitmq.listener.simple.default-requeue-rejected=false
```

## 4. Règles à respecter par les consommateurs

1. Déclarer sa **propre queue durable** (jamais `location.notifications`) et la lier à
   `skycast.events` avec la routing key `location.deleted` (et/ou `location.city.stored`).
2. Utiliser un converter JSON (`JacksonJsonMessageConverter` en Spring Boot 4,
   `Jackson2JsonMessageConverter` en Spring Boot 3) et des records propres au service avec
   `@JsonIgnoreProperties(ignoreUnknown = true)`.
3. Ne jamais dépendre du nom de classe Java de l'émetteur : MS1 publie du JSON à plat.
4. Rendre le traitement **idempotent** (par `cityId` ou `villeId`) : un message peut être livré
   deux fois ou rejoué.
5. Démarrer les consommateurs (qui créent leurs queues) avant de publier : un message publié sans
   queue liée est perdu.
6. En cas de doute, se resynchroniser via REST : `GET /cities/{cityId}` (`404` = ville supprimée).
   Ne jamais lire la base PostgreSQL de MS1 directement.
