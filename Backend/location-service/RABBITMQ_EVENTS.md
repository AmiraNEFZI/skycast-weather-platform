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

## 3. Configuration RabbitMQ de MS1

```java
public static final String EXCHANGE = "skycast.events";
public static final String CITY_STORED_ROUTING_KEY = "location.city.stored";
public static final String LOCATION_DELETED_ROUTING_KEY = "location.deleted";
public static final String NOTIFICATION_PROCESSED_ROUTING_KEY = "notification.processed";
public static final String LOCATION_NOTIFICATIONS_QUEUE = "location.notifications";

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
