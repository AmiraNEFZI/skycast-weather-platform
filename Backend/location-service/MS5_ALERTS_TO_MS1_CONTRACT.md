# Message pour MS5 (Notifications) — alertes par ville vers MS1

**De :** MS1 (Location & Geocoding)  
**À :** MS5 (Notifications / Alertes)  
**Sujet :** Configuration RabbitMQ pour la communication MS5 → MS1 (`alert.issued` / `alert.cancelled`)

---

Salut ! MS1 est prêt à consommer les alertes que MS5 déclenche pour une ville. C'est
**unidirectionnel (MS5 → MS1)** : MS5 publie, MS1 stocke une copie de lecture et l'expose via
`GET /cities/{cityId}/alerts`. MS1 n'a pas besoin de réponse de MS5 pour ce flux.

Les noms ci-dessous doivent être **exactement les mêmes**, sinon les messages partent mais
n'arrivent pas.

Le flux existant MS5 → MS1 `notification.processed` (`location.notifications`) reste inchangé :
il ne concerne que l'accusé de traitement de `location.deleted`.

---

## 1. Principe

MS5 publie **2 types d'événements** quand une alerte de ville est émise ou levée :

1. **`alert.issued`** → une alerte devient active pour une ville (ex. canicule, orage, pluie intense)
2. **`alert.cancelled`** → l'alerte n'est plus active

MS1 :

- crée et lie **ses propres queues durables** à `skycast.events` ;
- valide et enregistre l'état de l'alerte par `alertId` (idempotent) ;
- expose les alertes actives sur `GET /cities/{cityId}/alerts` (public, sans token).

**MS5 n'a pas besoin de déclarer les queues MS1** (`location.alerts.issued`,
`location.alerts.cancelled`, ni `location.notifications`).

---

## 2. Configuration commune

- **Exchange :** `skycast.events` (type **topic**, durable = true, autoDelete = false)
- **Format :** JSON (`content_type: application/json`, UTF-8), champs à plat
- **Routing keys publiées par MS5 :** `alert.issued`, `alert.cancelled`
- **Queues créées par MS1 :**
  - `location.alerts.issued` ← binding `alert.issued`
  - `location.alerts.cancelled` ← binding `alert.cancelled`
- **Identifiant de ville :** l'`id` numérique de MS1 (`cities.id`). Dans les événements :
  `cityId` (`Long`) **et/ou** `villeId` (la **même valeur en texte**, ex. `"6"`).
  Ne pas envoyer l'ancien slug REST (`"sfax"`) comme identifiant principal (MS1 le tolère
  seulement en secours si `cityId` est absent et que `villeId` n'est pas numérique).
- **Comment MS5 obtient le `cityId` :** appeler MS1 en REST, par exemple
  `GET http://localhost:8081/cities?name=Sfax` (ou via le Gateway `http://localhost:8085/cities?name=Sfax`) :
  le champ `id` de la réponse est le `cityId` à envoyer. Dans la même réponse, le champ REST
  `villeId` (`"sfax"`) est l'ancien slug de compatibilité : ne pas l'utiliser comme identifiant
  d'événement ; `villeId` d'événement = `String.valueOf(cityId)` (`"6"`).
- **Mise à jour d'une alerte :** pour modifier une alerte déjà émise (même ville), republier
  `alert.issued` avec le **même `alertId`** et un `occurredAt` plus récent : MS1 remplace l'état
  existant (pas de doublon).
- **Ne pas publier** sur les routing keys `irrigation.*` ni `location.*` pour ce flux.
- **Ne pas modifier** l'exchange `skycast.events` ni son type/durabilité.

> Les queues sont créées par MS1 au démarrage. Publier pour la première fois avant que MS1
> ait démarré (et créé les queues/bindings) perd le message côté RabbitMQ. Démarrer MS1 une
> fois avant les tests ; ensuite les queues sont durables et survivent aux redémarrages.

---

## 3. Les 2 événements publiés par MS5

### Événement 1 : `alert.issued` (alerte active pour une ville)

**Routing key :** `alert.issued`

```json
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

| Champ | Type | Obligatoire | Notes |
|---|---|---|---|
| `alertId` | Long | **oui** | identifiant de l'alerte côté MS5 (clé d'idempotence dans MS1) |
| `cityId` | Long | **oui*** | id numérique de la ville MS1 |
| `villeId` | String | **oui*** | même valeur que `cityId` en texte (`"6"`) |
| `cityName` | String | non | informatif ; MS1 utilise son propre nom de ville dans la réponse |
| `alertType` | String | **oui** | ex. `HEATWAVE`, `STORM`, `HEAVY_RAIN`, `WIND` |
| `severity` | String | **oui** | ex. `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `title` | String | non | titre affichable |
| `message` | String | non | texte de l'alerte |
| `occurredAt` | Instant ISO-8601 UTC | **oui** | date/heure d'émission, ex. `"2026-12-26T10:00:00Z"` |

\* Au moins l'un de `cityId` ou `villeId` est obligatoire ; si les deux sont fournis, ils
doivent désigner la même ville. Si MS5 ne connaît que le `villeId` numérique, il peut envoyer
`cityId` à `null` et `villeId` = `"6"`.

### Événement 2 : `alert.cancelled` (alerte levée)

**Routing key :** `alert.cancelled`

```json
{
  "alertId": 101,
  "cityId": 6,
  "villeId": "6",
  "reason": "Fin de l'épisode de canicule",
  "occurredAt": "2026-12-26T18:00:00Z"
}
```

| Champ | Type | Obligatoire | Notes |
|---|---|---|---|
| `alertId` | Long | **oui** | même `alertId` que l'alerte émise |
| `cityId` | Long | **oui*** | id numérique de la ville MS1 |
| `villeId` | String | **oui*** | même valeur que `cityId` en texte |
| `reason` | String | non | motif de levée (journalisé et conservé en base MS1) |
| `occurredAt` | Instant ISO-8601 UTC | **oui** | date/heure de levée |

\* Même règle que pour `alert.issued` : `cityId` et/ou `villeId` numérique.

> À la levée, toujours renvoyer le `alertId` d'origine (et la référence ville) avec un
> `occurredAt` postérieur à l'émission pour que MS1 applique l'annulation.

---

## 4. Ce que fait MS1 à la réception

- **Validation** : `alertId`, référence de ville existante dans MS1, `occurredAt`,
  `alertType`/`severity` pour `issued` sont obligatoires. Un message invalide ou une ville
  inconnue/supprimée est **rejeté sans requeue**
  (`default-requeue-rejected=false`) — pas de boucle infinie.
- **Idempotence** : l'état est indexé par `alertId` (upsert). Rejouer le même `alert.issued`
  ou `alert.cancelled` ne crée pas de doublon.
- **Ordre** : `occurredAt` fait foi. Un événement plus ancien que l'état déjà stocké est ignoré
  (ex. un ancien `alert.issued` rejoué après un `alert.cancelled` plus récent ne réactive pas
  l'alerte). Un `alert.cancelled` reçu avant l'`alert.issued` correspondant stocke une
  annulation et bloque ensuite un `alert.issued` plus ancien.
- **Ville supprimée dans MS1** : les alertes de la ville sont supprimées automatiquement
  (FK `ON DELETE CASCADE`). Un événement MS5 arrivant après suppression est rejeté sans requeue.
- **Champs inconnus** : ignorés (`@JsonIgnoreProperties(ignoreUnknown = true)`), donc MS5 peut
  ajouter des champs sans casser MS1.
- **Lecture** : `GET /cities/{cityId}/alerts` renvoie uniquement les alertes `ACTIVE`, triées de
  la plus récente à la plus ancienne. `404` si la ville n'existe pas dans MS1.

Exemple de réponse `GET /cities/6/alerts` (sans token) :

```json
[
  {
    "alertId": 101,
    "cityId": 6,
    "villeId": "6",
    "cityName": "Sfax",
    "alertType": "HEATWAVE",
    "severity": "HIGH",
    "title": "Canicule",
    "message": "Températures supérieures à 40°C attendues",
    "occurredAt": "2026-12-26T10:00:00Z",
    "status": "ACTIVE"
  }
]
```

Après `alert.cancelled` : `GET /cities/6/alerts` renvoie `[]`.

---

## 5. Code côté MS5 (producteur)

Les packages et noms de classes Java ci-dessous sont **indicatifs** : seuls l'exchange
(`skycast.events`), les routing keys (`alert.issued`, `alert.cancelled`), le format JSON et les
noms de champs comptent. Les imports sont omis (à adapter à MS5). Spring Boot 4 utilise
`JacksonJsonMessageConverter` (Spring Boot 3 : `Jackson2JsonMessageConverter`). Le
`RabbitTemplate` doit utiliser ce converter JSON (Spring Boot auto-configure celui du bean
`MessageConverter`).

### 5.1 Configuration RabbitMQ (émission uniquement)

```java
@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "skycast.events";

    public static final String ALERT_ISSUED_KEY = "alert.issued";
    public static final String ALERT_CANCELLED_KEY = "alert.cancelled";

    @Bean
    public TopicExchange skycastExchange() {
        // Mêmes arguments que MS1 et tous les autres services.
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        // Spring Boot 3 : new Jackson2JsonMessageConverter()
        return new JacksonJsonMessageConverter();
    }
}
// MS5 ne déclare PAS location.alerts.issued / location.alerts.cancelled :
// ces queues appartiennent à MS1, qui les crée et les lie à skycast.events.
```

### 5.2 Records des événements

```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertIssuedEvent(
        Long alertId, Long cityId, String villeId, String cityName,
        String alertType, String severity, String title, String message,
        Instant occurredAt) {}

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertCancelledEvent(
        Long alertId, Long cityId, String villeId, String reason,
        Instant occurredAt) {}
```

### 5.3 Publisher (ne fait jamais échouer le traitement métier MS5 si RabbitMQ est arrêté)

```java
@Service
public class AlertEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AlertEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AlertEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishIssued(AlertIssuedEvent event) {
        publish("alert.issued", event);
    }

    public void publishCancelled(AlertCancelledEvent event) {
        publish("alert.cancelled", event);
    }

    private void publish(String routingKey, Object event) {
        try {
            rabbitTemplate.convertAndSend("skycast.events", routingKey, event);
            log.info("Événement envoyé à RabbitMQ [{}] : {}", routingKey, event);
        } catch (AmqpException e) {
            log.warn("RabbitMQ indisponible, événement ignoré [{}] : {}", routingKey, e.getMessage());
        }
    }
}
```

Exemple d'appel quand MS5 déclenche une alerte pour la ville `6` (Sfax) :

```java
alertEventPublisher.publishIssued(new AlertIssuedEvent(
        101L, 6L, "6", "Sfax",
        "HEATWAVE", "HIGH", "Canicule",
        "Températures supérieures à 40°C attendues",
        Instant.now()));
```

Quand MS5 lève l'alerte :

```java
alertEventPublisher.publishCancelled(new AlertCancelledEvent(
        101L, 6L, "6", "Fin de l'épisode de canicule", Instant.now()));
```

---

## 6. Tester MS5 seul (sans MS5, via RabbitMQ UI)

1. Lancer RabbitMQ puis MS1 (port `8081`). Vérifier dans http://localhost:15672 →
   **Queues** : `location.alerts.issued` et `location.alerts.cancelled` existent (durables),
   liées à `skycast.events` avec les routing keys `alert.issued` / `alert.cancelled`.
2. Dans **Exchanges → `skycast.events` → Publish message** :
   - **Routing key :** `alert.issued`
   - **Properties :** `content_type = application/json`
   - **Payload :**
     ```json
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
   - Remplacer `6` par un `cityId` réel de MS1 (`GET http://localhost:8081/cities?name=Sfax`).
3. Vérifier :
   ```powershell
   Invoke-RestMethod "http://localhost:8081/cities/6/alerts"
   ```
   → l'alerte doit apparaître (`alertId: 101`, `status: "ACTIVE"`).
4. Republier le **même** message `alert.issued` : toujours **une seule** entrée (idempotence).
5. Publier sur `skycast.events` avec la routing key `alert.cancelled` :
   ```json
   {
     "alertId": 101,
     "cityId": 6,
     "villeId": "6",
     "reason": "Fin de l'épisode de canicule",
     "occurredAt": "2026-12-26T18:00:00Z"
   }
   ```
   → `GET /cities/6/alerts` renvoie `[]`. Republier le même `alert.issued` avec l'ancien
   `occurredAt` (`10:00:00Z`) : il est ignoré (reste `[]`).
6. Test négatif : publier `alert.issued` sans `alertId` ou avec un `cityId` inconnu → dans les
   logs MS1 le message est rejeté et **non remis en file** (pas de boucle) ; l'endpoint reste
   fonctionnel.

### Tester avec MS5

Une fois le publisher MS5 en place : déclencher une alerte (ou utiliser l'endpoint de test de
MS5 s'il existe), vérifier les logs MS5 (`Événement envoyé à RabbitMQ [alert.issued]`) puis
`GET /cities/{cityId}/alerts` sur MS1. Vérifier aussi `alert.cancelled`.

---

## 7. Checklist MS5

- [ ] Publier sur l'exchange existant `skycast.events` (topic, durable, autoDelete=false).
- [ ] Utiliser exactement les routing keys `alert.issued` et `alert.cancelled`.
- [ ] Envoyer du JSON (`content_type: application/json`) avec les champs du §3.
- [ ] `alertId` stable et fourni par MS5 ; `cityId`/`villeId` = id numérique MS1.
- [ ] `occurredAt` au format ISO-8601 UTC (`Instant`).
- [ ] Ne pas déclarer les queues MS1 (`location.alerts.*`, `location.notifications`).
- [ ] Ne jamais faire échouer le traitement métier MS5 si RabbitMQ est indisponible
      (`try/catch AmqpException` + `WARN`).
- [ ] Démarrer MS1 (qui crée ses queues) avant de publier pour la première fois.
- [ ] Ne pas committer de secrets / mots de passe RabbitMQ.

---

## 8. Questions ?

1. Vérifier que RabbitMQ tourne sur `localhost:5672` et que l'exchange `skycast.events` existe.
2. Vérifier que les queues `location.alerts.issued` / `location.alerts.cancelled` existent
   (MS1 démarré).
3. Tester manuellement dans RabbitMQ UI (routing key + `content_type=application/json`).
4. Vérifier les logs MS1 (`MS5 alert stored`, `MS5 alert cancelled`, ou l'erreur de rejet).

Bon courage !
