# Message aux équipes MS2 / MS3 / MS4 / MS5 / MS7 — Contrat MS1 (Location & Geocoding Service)

Salut à tous,

**MS1 est terminé et tourne.** Voici tout ce qu'il faut pour le consommer : API REST (communication
**synchrone**) et RabbitMQ (communication **asynchrone**). Vous pouvez donner ce fichier directement
à votre IA / assistant de code.

Règle d'or : **personne ne lit la base PostgreSQL de MS1** (elle lui appartient). On passe uniquement
par les API REST ci-dessous et par l'exchange `skycast.events`.

---

## 0. Accès au service

| Élément | Valeur |
|---|---|
| Nom Eureka | `ms1` |
| Gateway (recommandé) | `http://localhost:8085` |
| Port direct (sans Gateway) | `http://localhost:8081` |
| Base MS1 (interne, ne pas toucher) | PostgreSQL `skycast_location` |
| Exchange RabbitMQ | `skycast.events` (topic, durable) |
| UI RabbitMQ | http://localhost:15672 (`guest` / `guest`) |

Routes déjà configurées dans le Gateway (`Backend/Getway/Getway/.../application.properties`),
**sans réécriture de chemin** (MS1 sert ces URLs à la racine) :

```properties
spring.cloud.gateway.routes[1].id=LOCATION
spring.cloud.gateway.routes[1].uri=lb://ms1
spring.cloud.gateway.routes[1].predicates[0]=Path=/cities,/cities/**,/locations/**,/api/locations/**,/admin/cities,/admin/cities/**,/admin/countries,/admin/countries/**,/admin/timezones,/admin/timezones/**
```

- Le Gateway utilise Eureka (`lb://ms1`) : Eureka (8761), MS1 et le Gateway doivent tourner.
- ⚠️ Le Gateway actuel n'a **pas encore d'authentification** : les routes `/admin/**` sont ouvertes
  tant que Keycloak/JWT n'est pas ajouté au Gateway. Les autres services appellent surtout les
  routes publiques (`/cities`, `/locations`, `/api/locations`).

### Démarrer l'environnement de test

```powershell
# 1) Docker Desktop démarré, puis RabbitMQ + PostgreSQL de MS1 :
cd Backend\location-service
docker compose up -d

# 2) Eureka (port 8761) :
cd Backend\eureka
.\mvnw.cmd spring-boot:run

# 3) MS1 (port 8081) :
cd Backend\location-service
$env:DB_PASSWORD="postgres"; $env:DB_USERNAME="postgres"
$env:DB_URL="jdbc:postgresql://localhost:5432/skycast_location"
.\mvnw.cmd spring-boot:run

# 4) Gateway (port 8085) :
cd Backend\Getway\Getway
.\mvnw.cmd spring-boot:run
```

Flyway crée le schéma et insère le catalogue de départ (voir §5).

---

## 1. Les deux identifiants d'une ville (très important)

| Champ | Type | Rôle |
|---|---|---|
| `id` | `Long` (BIGINT) | Clé primaire MS1. **MS4 la stocke dans `locationId` / `defaultLocationId`.** |
| `villeId` | `String` | Identifiant **stable** (slug minuscule), utilisé par **MS2 et MS3** (et le front). |

- Format du `villeId` : `^[a-z0-9]+(?:-[a-z0-9]+)*$` (max 120), exemples : `tunis`, `sfax`, `la-marsa`.
- Si l'admin ne fournit pas de `villeId`, MS1 le génère depuis le nom (`La Marsa` → `la-marsa`) ;
  en cas de collision il ajoute un suffixe (`-2`, `-3`…).
- **Le `villeId` ne change jamais** quand on renomme une ville (seul `name` change).
- Ne codez pas les `id` numériques en dur : ils dépendent de l'ordre d'insertion de la base.
  Les `villeId` de départ, eux, sont fixes (§5). Pour récupérer l'`id` : `GET /cities?name=...` ou
  `GET /cities/by-ville/{villeId}`.
- Après suppression, l'`id` n'est jamais réutilisé, et l'événement `location.deleted` est publié.

### Format d'une ville (`CityResponse`)

```json
{
  "id": 6,
  "villeId": "sfax",
  "name": "Sfax",
  "latitude": 34.740600,
  "longitude": 10.760300,
  "countryId": 1,
  "countryCode": "TN",
  "country": "Tunisie",
  "timezoneId": 1,
  "timezone": "Africa/Tunis",
  "openMeteoId": null
}
```

| Champ | Type | Notes |
|---|---|---|
| `id` | number (BIGINT) | référence MS4 = `locationId` |
| `villeId` | string | référence MS2/MS3 (ex. `sfax`) |
| `name` | string | nom affichable |
| `latitude` / `longitude` | number | degrés décimaux (6 décimales) |
| `countryId` | number | id interne du pays |
| `countryCode` | string(2) ou `null` | code ISO alpha-2 (`TN`, `FR`) |
| `country` | string | nom du pays (`Tunisie`, `France`) |
| `timezoneId` | number | id interne du fuseau |
| `timezone` | string | nom IANA (`Africa/Tunis`) |
| `openMeteoId` | number ou `null` | id externe Open-Meteo si connu |

### Format d'erreur (RFC 9457 `ProblemDetail`)

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "City not found: 999999",
  "instance": "/cities/999999"
}
```

Codes utilisés : `400` requête invalide, `404` introuvable, `409` conflit/doublon,
`502` Open-Meteo indisponible. Le champ `detail` contient le message lisible.

---

## 2. API REST (communication synchrone)

### 2.1 Endpoints pour les autres microservices (publics)

| Méthode | Endpoint (via Gateway 8085) | Description | Succès |
|---|---|---|---|
| `GET` | `/cities?name={texte}` | Rechercher une ville par nom (2 à 100 caractères, insensible à la casse) | `200` liste `CityResponse` |
| `GET` | `/cities/{cityId}` | Ville par id numérique | `200` `CityResponse` |
| `GET` | `/cities/by-ville/{villeId}` | Ville par `villeId` String | `200` `CityResponse` |
| `GET` | `/locations/{villeId}` | **Alias pour MS3** (même réponse que `by-ville`) | `200` `CityResponse` |
| `GET` | `/api/locations/cities/{cityId}` | **Alias pour MS4** (même réponse que `/cities/{id}`) | `200` `CityResponse` |
| `GET` | `/cities/nearby?latitude=&longitude=&radius=` | Villes proches d'un point (rayon en km, défaut 50, min 0.1, max 500) | `200` liste `{city, distanceKm}` |
| `GET` | `/cities/geocode?name=&count=` | Géocodage Open-Meteo **lecture seule** (rien n'est enregistré) | `200` liste `GeocodingResultResponse` |

Détails utiles :

- **`GET /cities?name=`** : cherche d'abord dans PostgreSQL (max 20 résultats triés par nom).
  S'il n'y a **aucun** résultat local, MS1 interroge Open-Meteo, enregistre jusqu'à 5 candidats
  (nouveaux `id` + `villeId` générés, événements `location.city.stored` publiés) et les renvoie.
  Donc une recherche peut créer des villes en base — c'est normal et voulu.
  Codes : `200` (liste, éventuellement vide), `400` si `name` manquant / < 2 / > 100 caractères,
  `502` si Open-Meteo est injoignable.
- **`GET /cities/{id}`** et **`/cities/by-ville/{villeId}`** : `200` ou `404`.
- **`GET /cities/nearby`** : `latitude` ∈ [-90, 90], `longitude` ∈ [-180, 180], `radius` ∈ [0.1, 500] km.
  Réponse triée du plus proche au plus loin :
  ```json
  [
    { "city": { "id": 1, "villeId": "tunis", "name": "Tunis", "...": "..." }, "distanceKm": 0.0 }
  ]
  ```
  Codes : `200`, `400` si coordonnées/rayon invalides.
- **`GET /cities/geocode?name=&count=`** : `name` 2..100 caractères, `count` 1..10 (défaut 5).
  Réponse : `[{ "openMeteoId": 2988507, "name": "Paris", "admin1": "Ile-de-France",
  "country": "France", "countryCode": "FR", "timezone": "Europe/Paris",
  "latitude": 48.85341, "longitude": 2.3488 }]`. `200` / `400` / `502`.

### 2.2 Exemples d'appels pour chaque service

```powershell
# MS3 : récupérer une ville par son villeId String
Invoke-RestMethod "http://localhost:8085/locations/sfax"

# MS4 : vérifier qu'une ville existe avant d'ajouter un favori (200 = existe, 404 = supprimée/inconnue)
Invoke-RestMethod "http://localhost:8085/api/locations/cities/6"

# MS2 : retrouver une ville par nom
Invoke-RestMethod "http://localhost:8085/cities?name=Sfax"

# Front / recherche : par villeId ou par id
Invoke-RestMethod "http://localhost:8085/cities/by-ville/sfax"
Invoke-RestMethod "http://localhost:8085/cities/6"

# Recherche à proximité et géocodage brut
Invoke-RestMethod "http://localhost:8085/cities/nearby?latitude=36.8065&longitude=10.1815&radius=50"
Invoke-RestMethod "http://localhost:8085/cities/geocode?name=Paris&count=2"
```

```bash
# Équivalents curl
curl http://localhost:8085/locations/sfax
curl http://localhost:8085/api/locations/cities/6
curl "http://localhost:8085/cities?name=Sfax"
```

**Recommandation MS4** : appeler `GET /api/locations/cities/{cityId}` pour vérifier l'existence d'une
ville ; si `404`, supprimer la référence (`locationId` / `defaultLocationId`). Et écouter
`location.deleted` (§3) pour nettoyer les favoris.

### 2.3 Endpoints admin (pour info — rôle administrateur)

| Méthode | Endpoint | Corps / effet | Codes |
|---|---|---|---|
| `GET` | `/admin/cities?name=&page=&size=&sort=name` | Liste paginée : `{content, page, size, totalElements, totalPages}` (taille max 100) | `200` |
| `GET` | `/admin/cities/{cityId}` | Détail | `200` / `404` |
| `POST` | `/admin/cities` | Crée une ville (`CityRequest`) | `201` / `400` / `404` / `409` |
| `PUT` | `/admin/cities/{cityId}` | Modifie une ville (`villeId` reste stable) | `200` / `400` / `404` / `409` |
| `DELETE` | `/admin/cities/{cityId}` | Supprime et publie `location.deleted` | `204` / `404` |
| `GET` | `/admin/countries` | Liste des pays | `200` |
| `GET` | `/admin/countries/{id}` | Détail | `200` / `404` |
| `POST` | `/admin/countries` | `{ "name": "...", "isoCode": "TN" }` (`isoCode` optionnel, 2 lettres) | `201` / `400` / `409` |
| `PUT` | `/admin/countries/{id}` | Modifie | `200` / `400` / `404` / `409` |
| `DELETE` | `/admin/countries/{id}` | Supprime seulement si aucune ville ne l'utilise | `204` / `404` / `409` |
| `GET` | `/admin/timezones` | Liste des fuseaux | `200` |
| `GET` | `/admin/timezones/{id}` | Détail | `200` / `404` |
| `POST` | `/admin/timezones` | `{ "name": "...", "ianaName": "Europe/Paris" }` (`ianaName` validé) | `201` / `400` / `409` |
| `PUT` | `/admin/timezones/{id}` | Modifie | `200` / `400` / `404` / `409` |
| `DELETE` | `/admin/timezones/{id}` | Supprime seulement si aucune ville ne l'utilise | `204` / `404` / `409` |
| `POST` | `/admin/cities/validate` | Valide une liste de candidats | `200` |
| `POST` | `/admin/cities/detect-duplicates` | Détecte les doublons (filtre optionnel) | `200` |

**`CityRequest`** (création / modification) :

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

- `name` obligatoire (≤ 150), `latitude` ∈ [-90, 90], `longitude` ∈ [-180, 180],
  `countryId` et `timezoneId` obligatoires (sinon `404` s'ils n'existent pas),
  `openMeteoId` et `villeId` optionnels. Si `villeId` est fourni, il doit être un slug valide ;
  s'il existe déjà → `409`. Doublon `name` dans le même pays → `409`.

**`POST /admin/cities/validate`** : envoyer un tableau de `CityValidationRequest`
(`name, latitude, longitude, countryId, timezoneId, openMeteoId, villeId`) ; réponse :
`[{ "index": 0, "valid": true, "errors": [] }, { "index": 1, "valid": false, "errors": ["..."] }]`.

**`POST /admin/cities/detect-duplicates`** : corps optionnel
`{ "name": "...", "countryId": 1, "latitude": 36.5, "longitude": 10.5, "openMeteoId": 123 }` ;
réponse : `[{ "reason": "same name in the same country", "cities": [ ...CityResponse ] }]`
(raisons possibles : `same name in the same country`, `same Open-Meteo id`,
`same name within 1 km`).

---

## 3. RabbitMQ (communication asynchrone)

### 3.1 Un seul exchange pour toute la plateforme

```java
public static final String EXCHANGE = "skycast.events"; // TopicExchange, durable = true, autoDelete = false
```

Règles :
- **MS1 publie** sur `skycast.events`. MS1 ne déclare **jamais** les queues des autres services.
- **Chaque service consommateur crée sa PROPRE queue** (durable) et la lie à `skycast.events`
  avec la/les routing key(s) qui l'intéressent. RabbitMQ copie le message dans chaque queue liée.
  **Ne partagez pas une queue** entre deux services (sinon un seul reçoit le message).
- Les messages sont du **JSON** (`content_type: application/json`), pas du Java sérialisé.

### 3.2 Événements publiés par MS1

| Routing key | Événement | Quand |
|---|---|---|
| `location.city.stored` | `CityStoredEvent` | Ville créée, modifiée (admin) ou importée depuis Open-Meteo |
| `location.deleted` | `LocationDeletedEvent` | Ville supprimée par un admin |

Les deux sont publiés **après le commit** de la transaction (`@TransactionalEventListener(AFTER_COMMIT)`) :
si l'opération en base échoue/rollback, aucun événement n'est envoyé.

#### `location.deleted`

```json
{
  "cityId": 6,
  "villeId": "sfax",
  "cityName": "Sfax",
  "occurredAt": "2026-12-19T21:58:12.574863900Z"
}
```

| Champ | Type | Usage |
|---|---|---|
| `cityId` | number (BIGINT) | **MS4** : supprimer les favoris où `locationId = cityId`, vider `defaultLocationId` |
| `villeId` | string | **MS2 / MS3** : mettre à jour vos données (ex. parcelles passent à `TERMINEE`) |
| `cityName` | string | nom au moment de la suppression (logs / notifications) |
| `occurredAt` | string ISO-8601 UTC | `Instant` de la suppression |

#### `location.city.stored`

```json
{
  "cityId": 6,
  "villeId": "sfax",
  "openMeteoId": null,
  "name": "Sfax",
  "countryCode": "TN",
  "timezone": "Africa/Tunis",
  "latitude": 34.740600,
  "longitude": 10.760300
}
```

Utile pour tenir à jour un référentiel local ou un cache (créer/mettre à jour la ville).
En cas de renommage, `name` change mais `cityId` et `villeId` restent les mêmes.

#### Comportement si RabbitMQ est éteint

La suppression / création en base **réussit quand même** (la requête HTTP ne renvoie pas d'erreur) ;
MS1 logue un `WARN` (`Could not publish location.deleted event for cityId=...`) et l'événement est
perdu. Il n'y a pas d'Outbox : un consommateur qui doute peut toujours se resynchroniser via REST
(`GET /cities/{id}` → `404` = supprimée).

### 3.3 Comment consommer (côté MS2 / MS3 / MS4 / MS5 / MS7)

Exemple de configuration Spring (adaptez le nom de la queue à votre service) :

```java
@Configuration
public class MsXLocationRabbitConfig {

    public static final String EXCHANGE = "skycast.events";
    public static final String MY_QUEUE = "msx.location"; // une queue par service, jamais partagée

    @Bean
    public TopicExchange skycastExchange() {
        return new TopicExchange(EXCHANGE, true, false); // durable=true, autoDelete=false : IDENTIQUE partout
    }

    @Bean
    public Queue myLocationQueue() {
        return QueueBuilder.durable(MY_QUEUE).build();
    }

    @Bean
    public Binding myLocationDeletedBinding(Queue myLocationQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(myLocationQueue).to(skycastExchange).with("location.deleted");
        // Ajoutez une 2e binding avec "location.city.stored" si vous voulez aussi les créations/mises à jour.
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        // Spring Boot 4 / Spring AMQP 4 : JacksonJsonMessageConverter
        // Spring Boot 3 : Jackson2JsonMessageConverter
        return new JacksonJsonMessageConverter();
    }
}
```

Écoute :

```java
@RabbitListener(queues = "msx.location")
public void onLocationDeleted(LocationDeletedEvent event) {
    // event.cityId() / event.villeId() / event.cityName() / event.occurredAt()
}

public record LocationDeletedEvent(Long cityId, String villeId, String cityName, java.time.Instant occurredAt) {}

public record CityStoredEvent(
        Long cityId, String villeId, Long openMeteoId, String name,
        String countryCode, String timezone,
        java.math.BigDecimal latitude, java.math.BigDecimal longitude) {}
```

Notes :
- Les champs JSON sont exactement ceux des records ci-dessus. `occurredAt` est un ISO-8601 UTC
  (Jackson Boot 3 le désérialise en `Instant` si `JavaTimeModule` est enregistré — c'est le cas par
  défaut avec Spring Boot). Sinon, prenez `String occurredAt` et parsez avec `Instant.parse`.
- Utilisez un converter JSON (`Jackson2JsonMessageConverter` sur Boot 3, `JacksonJsonMessageConverter`
  sur Boot 4). Ne lisez pas le corps comme un `String` brut puis ne l'envoyez plus tel quel :
  si un service recevait encore `new String(body)` (ex. ancien `irrigation-service`), il doit
  maintenant **parser le JSON** et lire `villeId` / `cityId`.
- Les événements peuvent être rejoués/livrés une fois par queue : rendez votre traitement
  **idempotent** (par `cityId` ou `villeId`), pas de crash si la ville est déjà supprimée/mise à jour.

### 3.4 Réponse MS5 → MS1 (`notification.processed`)

MS1 consomme la réponse de MS5 sur **sa propre queue** `location.notifications`, déjà liée à
`skycast.events` avec la routing key `notification.processed`. **Ne déclarez pas cette queue.**

Côté MS5, après avoir traité un `LocationDeleted` :

```java
rabbitTemplate.convertAndSend("skycast.events", "notification.processed", replyPayload);
```

Aujourd'hui MS1 logue simplement le corps reçu (`NotificationReplyListener`). Envoyez de préférence
un JSON simple (ex. `{"cityId":6,"villeId":"sfax","status":"processed"}`).

### 3.5 Tester RabbitMQ (procédure identique à celle validée pour MS1)

1. RabbitMQ + MS1 démarrés. UI http://localhost:15672 → **Exchanges** : `skycast.events`
   (type `topic`, `D` durable) existe.
2. **Queues and Streams → Add a new queue** : créez votre queue de test, par ex. `test.ms2`
   (`Durable`).
3. **Exchanges → `skycast.events` → Bindings → Add binding** :
   - To queue : `test.ms2`
   - Routing key : `location.deleted`
4. Créez puis supprimez une ville de test via le Gateway :
   ```powershell
   $body = @{ name="Test MS2 City"; latitude=36.5; longitude=10.5; countryId=1; timezoneId=1 } | ConvertTo-Json
   $c = Invoke-RestMethod "http://localhost:8085/admin/cities" -Method Post -ContentType "application/json" -Body $body
   (Invoke-WebRequest "http://localhost:8085/admin/cities/$($c.id)" -Method Delete -UseBasicParsing).StatusCode   # 204
   ```
5. **Queues → `test.ms2` → Get messages** (choisir `Ack Mode: Nack message requeue true` pour
   garder le message) : vous devez voir
   ```json
   {"cityId":12,"villeId":"test-ms2-city","cityName":"Test MS2 City","occurredAt":"2026-12-19T21:58:12.574863900Z"}
   ```
   avec `content_type: application/json`, `exchange: skycast.events`, `routing_key: location.deleted`.
   Si vous avez aussi lié `location.city.stored`, vous verrez d'abord l'événement de création.
6. Test négatif : `docker compose stop rabbitmq` → supprimez une autre ville → `204` + `WARN` dans
   les logs MS1 ; puis `docker compose start rabbitmq`.

### 3.6 Si vous utilisez un autre langage / une autre version Spring

- Exchange : `skycast.events`, type `topic`, durable, auto-delete `false`.
- Queue : durable, de votre côté, liée avec la routing key `location.deleted` (et/ou `location.city.stored`).
- Message : JSON UTF-8, `content_type=application/json`, body exactement comme les exemples §3.2.
- Ne publiez rien sur `location.events` (ancien exchange abandonné) : tout passe par `skycast.events`.

---

## 4. Qui fait quoi (résumé par microservice)

| Service | Synchrone (REST) | Asynchrone (RabbitMQ) |
|---|---|---|
| **MS2** | `GET /cities?name=` pour retrouver le `villeId` d'une ville | Écoute `location.deleted` → `villeId` (String) ; éventuellement `location.city.stored` |
| **MS3** | `GET /locations/{villeId}` (ou `/cities/by-ville/{villeId}`) | Écoute `location.deleted` → `villeId` (String) |
| **MS4** | `GET /api/locations/cities/{cityId}` (ou `/cities/{id}`) pour vérifier l'existence ; stocke `id` comme `locationId` | Écoute `location.deleted` → `cityId` (Long) : supprimer favoris + vider `defaultLocationId` |
| **MS5** | — (ou `/cities/{id}` pour le texte d'une notification) | Écoute `location.deleted` ; publie la réponse sur `skycast.events` / `notification.processed` |
| **MS7** | selon besoin : `/cities`, `/cities/nearby`, `/cities/by-ville/{villeId}` | Crée sa queue, lie `location.deleted` et/ou `location.city.stored` |

---

## 5. Catalogue de départ (données seed)

Pays : `Tunisie (TN)` (id 1), `France (FR)` (id 2).
Fuseaux : `Africa/Tunis` (id 1), `Europe/Paris` (id 2).

| Ville | `villeId` | Pays | Fuseau |
|---|---|---|---|
| Tunis | `tunis` | TN | Africa/Tunis |
| Sousse | `sousse` | TN | Africa/Tunis |
| Sfax | `sfax` | TN | Africa/Tunis |
| Monastir | `monastir` | TN | Africa/Tunis |
| La Marsa | `la-marsa` | TN | Africa/Tunis |
| Ariana | `ariana` | TN | Africa/Tunis |
| Paris | `paris` | FR | Europe/Paris |

⚠️ Les `id` numériques de ces lignes dépendent de la base (ne les codez pas en dur) ; les `villeId`
sont stables et peuvent être utilisés directement, par ex. `GET /locations/tunis`.

---

## 6. Checklist pour l'IA / le développeur du service consommateur

- [ ] Ne pas se connecter à la base PostgreSQL de MS1 ; passer par REST + RabbitMQ.
- [ ] Déclarer **sa propre queue durable** et la lier à `skycast.events` (`location.deleted` et/ou
      `location.city.stored`). Ne jamais déclarer `location.notifications` (queue de MS1).
- [ ] Utiliser un converter JSON (pas de lecture String brute) ; records avec les champs exacts §3.2.
- [ ] MS4 : identifiant = `cityId` (number) ; MS2/MS3 : identifiant = `villeId` (string).
- [ ] Gérer l'idempotence et le cas « événement manqué » (vérifier via REST).
- [ ] Utiliser le Gateway `http://localhost:8085` (ou `lb://ms1` via Eureka) ; pas de réécriture
      de chemin côté Gateway pour MS1.
- [ ] Vérifier avec la procédure §3.5 qu'un `location.deleted` arrive bien dans votre queue de test.

Bon courage, et dites-moi si un champ ou un endpoint manque pour votre service.
