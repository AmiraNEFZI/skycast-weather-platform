# Contrat final MS1 — Location & Geocoding Service (SkyCast)

> Document de remise pour l'équipe (MS2 / MS3 / MS4 / MS5 / MS7 + intégrateur).
> Version finale — 26/12/2026. Ce document remplace `MS1_CONSUMER_CONTRACT.md` comme référence
> unique pour consommer MS1.

---

## 0. L'essentiel en une minute

| Élément | Valeur |
|---|---|
| Nom Eureka | `ms1` |
| Port direct MS1 | `8081` (`http://localhost:8081`) |
| Via Gateway (recommandé) | `http://localhost:8085` |
| Base PostgreSQL dédiée MS1 | `skycast_location` (conteneur Docker `ms1-postgres` / `skycast-ms1-postgres`) |
| RabbitMQ | échange `skycast.events` (topic, durable), UI `http://localhost:15672` |
| Keycloak | realm `SkyCast` — **conteneurs sur `8180`**, pas le Keycloak Windows `8080` |
| Healthcheck | `GET /actuator/health` → `{"status":"UP"}` |
| Image Docker | `<compte-dockerhub>/skycast-ms1:1.0` (publique) |
| Bloc compose | `Backend/location-service/docker-compose.ms1.yml` |
| Variables d'env | `Backend/location-service/.env.example` |

**Identifiant de ville du projet = l'`id` numérique de MS1 (`cities.id`).**
Dans les événements RabbitMQ : `cityId` (`Long`) et `villeId` = **le même id en texte** (`"6"`).
Dans l'API REST MS1 : `id` est l'identifiant projet ; le champ REST `villeId` reste l'ancien slug
technique (`sfax`) pour compatibilité uniquement — **ne pas l'utiliser comme identifiant projet**.

**Règles d'or :**
- Ne jamais se connecter à la base PostgreSQL de MS1 : uniquement REST + RabbitMQ.
- Ne jamais déclarer la queue `location.notifications` (queue privée de MS1) ni les queues des autres.
- Chaque service consommateur crée sa propre queue durable liée à `skycast.events`.
- Messages RabbitMQ = JSON à plat (pas de Java sérialisé).
- Ne pas modifier le compose commun : envoyer le bloc `docker-compose.ms1.yml` à l'intégrateur.
- Ne jamais commiter `.env`, `target/`, des jars, tokens ou mots de passe.

---

## 1. Démarrage & Docker

### 1.1 Développement local (sans conteneur MS1)

Prérequis : Docker Desktop, Java 17, Maven wrapper, Eureka (`8761`), Gateway (`8085`), Keycloak
(`8080` en local Windows ou `8180` en conteneur selon votre configuration).

```powershell
# 1) PostgreSQL + RabbitMQ pour MS1 (fichier docker-compose.yml existant du dossier MS1)
cd Backend\location-service
docker compose up -d

# 2) Eureka (port 8761) — copie partagée Backend\eureka
cd Backend\eureka
.\mvnw.cmd spring-boot:run

# 3) MS1 (port 8081)
cd Backend\location-service
$env:DB_PASSWORD="postgres"
$env:DB_USERNAME="postgres"
$env:DB_URL="jdbc:postgresql://localhost:5432/skycast_location"
.\mvnw.cmd spring-boot:run

# 4) Gateway (port 8085) — copie partagée Backend\Getway\Getway
cd Backend\Getway\Getway
.\mvnw.cmd spring-boot:run
```

Flyway crée le schéma et insère le catalogue de départ au démarrage (voir §8).

Variables lues par MS1 en local (toutes surchargeables) :

| Variable | Défaut local |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/skycast_location` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | *(vide)* |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `localhost` / `5672` |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `guest` / `guest` |
| `EUREKA_URL` | `http://localhost:8761/eureka/` |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8080/realms/SkyCast` |
| `KEYCLOAK_JWK_SET_URI` | `http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs` |

### 1.2 Version Docker finale de MS1

Le dossier `Backend/location-service/` contient :

- `Dockerfile` : build multi-stage Maven 17 → JRE 17 Alpine, utilisateur non-root `skycast`,
  port `8081`, healthcheck sur `/actuator/health`.
- `.dockerignore` : exclut `target/`, `.env`, `.git`, `.idea`, etc.
- `.env.example` : valeurs fictives à copier en `.env` (jamais commité).
- `docker-compose.ms1.yml` : bloc prêt à être fusionné par l'intégrateur dans le compose commun.

Construire l'image (remplacer `<compte-dockerhub>` par le compte Docker Hub de l'équipe) :

```bash
cd Backend/location-service
docker build -t <compte-dockerhub>/skycast-ms1:1.0 .
# Pour tester en local, un tag simple suffit :
docker build -t skycast-ms1:1.0 .
```

Pousser l'image publique (après `docker login`) :

```bash
docker push <compte-dockerhub>/skycast-ms1:1.0
```

> ⚠️ Si le tag `your-dockerhub-account/skycast-ms1:1.0` est encore présent dans
> `.env.example` ou `docker-compose.ms1.yml`, remplacer `your-dockerhub-account` par le compte
> Docker Hub réel avant de pousser ou de transmettre le bloc.

#### Bloc compose à envoyer à l'intégrateur

Fichier : `Backend/location-service/docker-compose.ms1.yml`. Il déclare **MS1 et sa propre base
PostgreSQL** ; l'intégrateur le fusionne dans le compose commun (ne pas modifier le compose commun
soi-même).

```yaml
services:
  ms1:
    image: ${MS1_IMAGE:-your-dockerhub-account/skycast-ms1:1.0}
    container_name: skycast-ms1
    ports:
      - "${MS1_PORT:-8081}:8081"
    environment:
      DB_URL: ${MS1_DB_URL:-jdbc:postgresql://ms1-postgres:5432/skycast_location}
      DB_USERNAME: ${MS1_DB_USERNAME:-postgres}
      DB_PASSWORD: ${MS1_DB_PASSWORD:-postgres}
      RABBITMQ_HOST: ${RABBITMQ_HOST:-rabbitmq}
      RABBITMQ_PORT: ${RABBITMQ_PORT:-5672}
      RABBITMQ_USERNAME: ${RABBITMQ_USERNAME:-guest}
      RABBITMQ_PASSWORD: ${RABBITMQ_PASSWORD:-guest}
      EUREKA_URL: ${EUREKA_URL:-http://eureka:8761/eureka/}
      KEYCLOAK_ISSUER_URI: ${KEYCLOAK_ISSUER_URI:-http://keycloak:8180/realms/SkyCast}
      KEYCLOAK_JWK_SET_URI: ${KEYCLOAK_JWK_SET_URI:-http://keycloak:8180/realms/SkyCast/protocol/openid-connect/certs}
    depends_on:
      ms1-postgres:
        condition: service_healthy
    restart: unless-stopped

  ms1-postgres:
    image: postgres:16-alpine
    container_name: skycast-ms1-postgres
    environment:
      POSTGRES_DB: ${MS1_DB_NAME:-skycast_location}
      POSTGRES_USER: ${MS1_DB_USERNAME:-postgres}
      POSTGRES_PASSWORD: ${MS1_DB_PASSWORD:-postgres}
    volumes:
      - ms1-pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U $${POSTGRES_USER} -d $${POSTGRES_DB}"]
      interval: 5s
      timeout: 5s
      retries: 10
    restart: unless-stopped

volumes:
  ms1-pgdata:
```

Points à respecter lors de l'intégration :
- MS1 a **sa propre base** (`ms1-postgres`, volume `ms1-pgdata`) ; aucun autre service n'y accède.
- Le port hôte `8081` est réservé à MS1 (Eureka `8761`, Gateway `8085`, MS2 `9082`, etc. ne
  doivent pas entrer en conflit).
- `KEYCLOAK_ISSUER_URI` doit correspondre exactement au champ `iss` des tokens utilisés (nom de
  service + hostname + port réels du Keycloak du compose commun). Adapter
  `KEYCLOAK_ISSUER_URI` / `KEYCLOAK_JWK_SET_URI` si le service Keycloak ne s'appelle pas
  `keycloak` ou n'écoute pas sur `8180` dans le réseau Docker.
- Les tokens émis par le **Keycloak Windows sur `8080`** sont refusés par les conteneurs qui
  attendent ceux du **Keycloak exposé sur `8180`**.
- `keycloak/realm-export.json` reste la référence commune, sans secrets ni utilisateurs. Chacun
  crée ses utilisateurs de test dans son Keycloak local.
- Le healthcheck Docker appelle `/actuator/health` (dépendance Actuator ajoutée dans `pom.xml`).

Test rapide du conteneur seul (infrastructure locale déjà démarrée, Keycloak sur `localhost:8180`) :

```bash
docker run --rm -p 8081:8081 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/skycast_location \
  -e DB_PASSWORD=postgres \
  -e RABBITMQ_HOST=host.docker.internal \
  -e RABBITMQ_USERNAME=guest -e RABBITMQ_PASSWORD=guest \
  -e EUREKA_URL=http://host.docker.internal:8761/eureka/ \
  -e KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/SkyCast \
  -e KEYCLOAK_JWK_SET_URI=http://host.docker.internal:8180/realms/SkyCast/protocol/openid-connect/certs \
  skycast-ms1:1.0
```

Vérification : `GET http://localhost:8081/actuator/health` → `{"status":"UP"}`.

### 1.3 Configuration Gateway requise (côté intégrateur / Amira)

Le Gateway partagé (`Backend/Getway/Getway`, port `8085`) doit contenir **deux éléments** pour
exposer MS1. Ils sont maintenus par l'intégratrice / Amira : ne pas les modifier dans le compose
ou le code d'un autre service, les signaler si absents.

Route à ajouter dans `application.properties` du Gateway :

```properties
# MS1 (Location & Geocoding): pas de rewrite, MS1 sert ces URLs à la racine
spring.cloud.gateway.routes[2].id=LOCATION
spring.cloud.gateway.routes[2].uri=lb://ms1
spring.cloud.gateway.routes[2].predicates[0]=Path=/cities,/cities/**,/locations/**,/api/locations/**,/admin/cities,/admin/cities/**,/admin/countries,/admin/countries/**,/admin/timezones,/admin/timezones/**
```

Autoriser les GET publics MS1 dans `SecurityConfig.java` du Gateway (les `/admin/**` restent
protégés et MS1 vérifie aussi `ROLE_ADMIN`) :

```java
.pathMatchers(HttpMethod.GET,
        "/cities", "/cities/**",
        "/locations/**",
        "/api/locations/**").permitAll()
```

> État actuel : `Backend/Getway` sur la branche `ahmed` distante ne contient pas encore ces deux
> ajouts (ils existent dans la copie locale de travail d'Amira, non commitée). En attendant leur
> merge, appeler MS1 directement sur `http://localhost:8081`, ou demander à l'intégratrice de les
> intégrer. Sans la route Gateway, `/cities` via `8085` renvoie `404`/`500` ; sans le `permitAll`,
> les GET publics via `8085` renvoient `401`.

---

## 2. Identifiant de ville & formats

### 2.1 Identifiant unique du projet (contrat commun §4)

**L'identifiant de ville du projet est l'`id` numérique de MS1 (`cities.id`).**

| Champ | Type | Rôle |
|---|---|---|
| `id` (REST) | `Long` (BIGINT) | **Identifiant projet** = `cityId`. MS4 le stocke dans `locationId` / `defaultLocationId`. |
| `cityId` (événements) | `Long` | Même id numérique. |
| `villeId` (événements et MS2–MS7) | `String` | **La même valeur que `cityId`, écrite en texte** (ex. `"1"`, `"6"`). |
| `villeId` (REST `CityRequest`/`CityResponse`) | `String` | Ancien slug technique MS1 (ex. `sfax`), conservé uniquement pour compatibilité et les alias `/cities/by-ville/{slug}`, `/locations/{slug}`. **Ne pas l'utiliser comme identifiant projet.** |

- Dans **tous les événements** MS1 : `cityId` (`Long`) **ET** `villeId` (même valeur en texte)
  **ET** `cityName` / nom quand connu.
- Ne jamais coder les `id` numériques en dur : ils dépendent de l'ordre d'insertion en base.
- Pour récupérer une ville : **`GET /cities/{cityId}`** (canonique) ou `GET /cities?name=...`.
- Le slug REST (`villeId`) reste stable lors d'un renommage, mais ce n'est pas l'identifiant du
  contrat.
- Après suppression, l'`id` n'est jamais réutilisé et l'événement `location.deleted` est publié.

### 2.2 Format d'une ville (`CityResponse`)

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
| `id` | number (BIGINT) | identifiant projet = `cityId` des événements, référence MS4 = `locationId` |
| `villeId` | string | ancien slug MS1 (ex. `sfax`), compatibilité REST uniquement |
| `name` | string | nom de la ville (correspond à `cityName` dans les événements) |
| `latitude` / `longitude` | number | degrés décimaux (6 décimales) |
| `countryId` | number | id interne du pays |
| `countryCode` | string(2) ou `null` | code ISO alpha-2 (`TN`, `FR`) |
| `country` | string | nom du pays (`Tunisie`, `France`) |
| `timezoneId` | number | id interne du fuseau |
| `timezone` | string | nom IANA (`Africa/Tunis`) |
| `openMeteoId` | number ou `null` | id externe Open-Meteo si connu |

### 2.3 Format d'erreur (RFC 9457 `ProblemDetail`)

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "City not found: 999999",
  "instance": "/cities/999999"
}
```

Codes utilisés : `400` requête invalide, `401` non authentifié, `403` rôle insuffisant / refusé,
`404` introuvable, `409` conflit/doublon ou ressource utilisée, `502` réponse illisible ou
Open-Meteo/MS2 indisponible, `503` service distant (MS2) indisponible. Le champ `detail` contient
le message lisible à afficher.

---

## 3. API REST

Tous les chemins ci-dessous fonctionnent à l'identique via le Gateway (`http://localhost:8085`)
ou directement sur MS1 (`http://localhost:8081`).

### 3.1 Endpoints publics (sans token)

| Méthode | Endpoint | Description | Succès |
|---|---|---|---|
| `GET` | `/cities?name={texte}` | Recherche par nom (2 à 100 caractères, insensible à la casse) | `200` liste `CityResponse` |
| `GET` | `/cities/{cityId}` | **Canonique** : ville par id numérique (`cityId`) | `200` `CityResponse` |
| `GET` | `/cities/by-ville/{villeId}` | **Legacy** : ville par ancien slug MS1 (`villeId` REST, ex. `sfax`) | `200` `CityResponse` |
| `GET` | `/locations/{villeId}` | **Alias legacy pour MS3** (ancien slug) — préférer `/cities/{cityId}` | `200` `CityResponse` |
| `GET` | `/api/locations/cities/{cityId}` | **Alias legacy pour MS4** — préférer `/cities/{cityId}` | `200` `CityResponse` |
| `GET` | `/cities/nearby?latitude=&longitude=&radius=` | Villes proches d'un point (rayon km, défaut `50`, min `0.1`, max `500`) | `200` liste `{city, distanceKm}` |
| `GET` | `/cities/geocode?name=&count=` | Géocodage Open-Meteo **lecture seule** (rien n'est enregistré) | `200` liste `GeocodingResultResponse` |
| `GET` | `/cities/{cityId}/alerts` | Alertes **actives** de la ville, miroir asynchrone des événements MS5 (`alert.issued` / `alert.cancelled`), plus récentes d'abord | `200` liste `CityAlertResponse` (ou `[]`), `404` si ville inconnue |

Détails :

- **`GET /cities?name=`** : cherche d'abord dans PostgreSQL (max 20 résultats triés par nom).
  S'il n'y a **aucun** résultat local, MS1 interroge Open-Meteo, enregistre jusqu'à 5 candidats
  (nouveaux `id`, événements `location.city.stored` publiés) et les renvoie. Une recherche peut
  donc créer des villes en base — c'est normal et voulu. Codes : `200` (liste éventuellement
  vide), `400` si `name` manquant / < 2 / > 100 caractères, `502` si Open-Meteo est injoignable.
- **`GET /cities/{cityId}`** : `200` ou `404`. **`/cities/by-ville/{villeId}`** (ancien slug) :
  `200` ou `404`. Les consommateurs du contrat appellent uniquement `/cities/{cityId}`.
- **`GET /cities/nearby`** : `latitude` ∈ [-90, 90], `longitude` ∈ [-180, 180],
  `radius` ∈ [0.1, 500] km. Réponse triée du plus proche au plus loin :
  ```json
  [
    { "city": { "id": 1, "villeId": "tunis", "name": "Tunis" }, "distanceKm": 0.0 }
  ]
  ```
  Codes : `200`, `400` si coordonnées/rayon invalides.
- **`GET /cities/geocode?name=&count=`** : `name` 2..100 caractères, `count` 1..10 (défaut 5).
  Réponse :
  ```json
  [{
    "openMeteoId": 2988507,
    "name": "Paris",
    "admin1": "Ile-de-France",
    "country": "France",
    "countryCode": "FR",
    "timezone": "Europe/Paris",
    "latitude": 48.85341,
    "longitude": 2.3488
  }]
  ```
  Codes : `200` / `400` / `502`.

### 3.2 Enrichissement « restrictions d'irrigation » (authentifié USER ou ADMIN)

| Méthode | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/cities/{cityId}/restrictions` | Bearer token Keycloak rôle `user` ou `admin` | Restriction active d'arrosage pour une ville |

Fonctionnement :
1. MS1 vérifie d'abord que la ville existe dans sa base (`404` si inconnue).
2. MS1 appelle **MS2 `irrigation-service`** en synchrone via **OpenFeign + Eureka** (nom Eureka
   `irrigation-service`, aucun host/port en dur) sur
   `GET /api/irrigation/restrictions/actives?villeId={cityId}` avec `villeId` = l'id numérique en
   texte (ex. `"6"`).
3. MS1 **transfère le header `Authorization`** de l'appelant à MS2 (MS2 applique les mêmes droits
   Keycloak qu'à l'appelant) ; timeouts : connexion 2 s, lecture 5 s.
4. Réponse : liste de `RestrictionResponse` (`id`, `villeId`, `dateDebut`, `dateFin`, `motif`,
   `creePar`, `statut`) ; champs inconnus ignorés (`@JsonIgnoreProperties(ignoreUnknown = true)`).
5. Traduction d'erreurs : `404` introuvable, `409` conflit, `401`/`403` si MS2 refuse le token,
   `502` si la réponse MS2 est illisible, **`503`** si MS2 n'est pas joignable / pas enregistré
   dans Eureka (`detail: "Irrigation service is currently unavailable. Please try again later."`).

Sans token : `401`. Avec un token `user` ou `admin` valide : `200` (ou erreur traduite ci-dessus).
MS1 ne stocke rien pour cet endpoint.

### 3.3 Endpoints admin (rôle `admin` obligatoire)

Tous les endpoints `/admin/**` exigent un Bearer token Keycloak avec le rôle **`admin`** (vérifié
par le Gateway et par MS1 : `401` sans token, `403` avec un token `user`).

| Méthode | Endpoint | Corps / effet | Codes |
|---|---|---|---|
| `GET` | `/admin/cities?name=&page=&size=&sort=name` | Liste paginée `{content, page, size, totalElements, totalPages}` (taille max **100**) | `200` |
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
  `countryId` et `timezoneId` obligatoires (`404` s'ils n'existent pas),
  `openMeteoId` et `villeId` optionnels.
- `villeId` : slug minuscule `a-z0-9` séparé par `-` (ex. `la-marsa`), max 120 ; s'il existe déjà
  → `409`. S'il est omis à la création, MS1 génère un slug unique à partir du nom. À la mise à
  jour, le slug existant est conservé (stable).
- Doublon `name` dans le même pays → `409`.
- `POST /admin/cities/validate` : envoyer un tableau de `CityValidationRequest`
  (`name, latitude, longitude, countryId, timezoneId, openMeteoId, villeId`) ; réponse :
  `[{ "index": 0, "valid": true, "errors": [] }, { "index": 1, "valid": false, "errors": ["..."] }]`.
- `POST /admin/cities/detect-duplicates` : corps optionnel
  `{ "name": "...", "countryId": 1, "latitude": 36.5, "longitude": 10.5, "openMeteoId": 123 }` ;
  réponse : `[{ "reason": "same name in the same country", "cities": [ ...CityResponse ] }]`
  (raisons : `same name in the same country`, `same Open-Meteo id`, `same name within 1 km`).

> Les écritures admin (création/modification/suppression) publient les événements RabbitMQ
> **après commit** de la transaction. Une erreur/rollback n'envoie donc aucun événement.

### 3.4 Exemples d'appels

```powershell
# Public — via Gateway (8085) ou MS1 direct (8081)
Invoke-RestMethod "http://localhost:8081/cities/6"
Invoke-RestMethod "http://localhost:8081/cities?name=Sfax"
Invoke-RestMethod "http://localhost:8081/cities/nearby?latitude=36.8065&longitude=10.1815&radius=50"
Invoke-RestMethod "http://localhost:8081/cities/geocode?name=Paris&count=2"

# Authentifié (user ou admin) : restrictions d'arrosage
$headers = @{ Authorization = "Bearer $token" }
Invoke-RestMethod "http://localhost:8081/cities/6/restrictions" -Headers $headers

# Admin : créer puis supprimer une ville
$body = @{ name="Test MS2 City"; latitude=36.5; longitude=10.5; countryId=1; timezoneId=1 } | ConvertTo-Json
$c = Invoke-RestMethod "http://localhost:8081/admin/cities" -Method Post -ContentType "application/json" -Headers $headers -Body $body
(Invoke-WebRequest "http://localhost:8081/admin/cities/$($c.id)" -Method Delete -Headers $headers -UseBasicParsing).StatusCode   # 204
```

```bash
# Équivalents curl
curl http://localhost:8081/cities/6
curl "http://localhost:8081/cities?name=Sfax"
curl -H "Authorization: Bearer $TOKEN" http://localhost:8081/cities/6/restrictions
```

**Recommandation MS4** : appeler `GET /cities/{cityId}` pour vérifier l'existence d'une ville ;
si `404`, supprimer la référence (`locationId` / `defaultLocationId`). Et écouter
`location.deleted` pour nettoyer les favoris. Ne plus utiliser `/api/locations/cities/{cityId}` ni
`/locations/{villeId}` (alias legacy temporaires).

---

## 4. RabbitMQ (communication asynchrone)

### 4.1 Un seul exchange pour toute la plateforme

```java
public static final String EXCHANGE = "skycast.events"; // TopicExchange, durable = true, autoDelete = false
```

Règles :
- **MS1 publie** sur `skycast.events`. MS1 ne déclare **jamais** les queues des autres services.
- **Chaque service consommateur crée sa PROPRE queue durable** et la lie à `skycast.events` avec
  la/les routing key(s) qui l'intéressent. RabbitMQ copie le message dans chaque queue liée.
  **Ne partagez pas une queue** entre deux services (sinon un seul reçoit le message).
- Les messages sont du **JSON** (`content_type: application/json`), pas du Java sérialisé.

### 4.2 Événements publiés par MS1

| Routing key | Événement | Quand |
|---|---|---|
| `location.city.stored` | `CityStoredEvent` | Ville créée, modifiée (admin) ou importée depuis Open-Meteo |
| `location.deleted` | `LocationDeletedEvent` | Ville supprimée par un admin |

Les deux sont publiés **après le commit** (`@TransactionalEventListener(AFTER_COMMIT)`) : si
l'opération en base échoue/rollback, aucun événement n'est envoyé.

#### `location.deleted`

```json
{
  "cityId": 6,
  "villeId": "6",
  "cityName": "Sfax",
  "occurredAt": "2026-12-19T21:58:12.574863900Z"
}
```

| Champ | Type | Usage |
|---|---|---|
| `cityId` | number (BIGINT) | **MS4** : supprimer les favoris où `locationId = cityId`, vider `defaultLocationId` |
| `villeId` | string | **MS2 / MS3 / MS4 / MS5 / MS7** : même valeur que `cityId` en texte (`"6"`) |
| `cityName` | string | nom au moment de la suppression (logs / notifications) |
| `occurredAt` | string ISO-8601 UTC | `Instant` de la suppression |

#### `location.city.stored`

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

| Champ | Type | Usage |
|---|---|---|
| `cityId` | number (BIGINT) | identifiant projet |
| `villeId` | string | même valeur que `cityId` en texte (`"6"`) |
| `cityName` | string | nom de la ville (champ contrat) |
| `occurredAt` | string ISO-8601 UTC | `Instant` de création / mise à jour |
| `openMeteoId` | number ou `null` | id externe Open-Meteo si connu |
| `name` | string | alias historique de `cityName`, conservé (champ additif) |
| `countryCode` | string(2) ou `null` | code ISO alpha-2 |
| `timezone` | string | fuseau IANA |
| `latitude`, `longitude` | number | degrés décimaux |

Utile pour tenir à jour un référentiel local ou un cache (créer/mettre à jour la ville). En cas de
renommage, `cityName`/`name` changent mais `cityId` et `villeId` restent les mêmes. Les champs
obligatoires du contrat sont `cityId`, `villeId`, `cityName` et `occurredAt` ; on peut ajouter des
champs, jamais en retirer ni les renommer.

#### Comportement si RabbitMQ est éteint

La suppression / création en base **réussit quand même** (la requête HTTP ne renvoie pas
d'erreur) ; MS1 logue un `WARN` (`Could not publish location.deleted event for cityId=...`) et
l'événement est perdu. Il n'y a pas d'Outbox : un consommateur qui doute peut toujours se
resynchroniser via REST (`GET /cities/{id}` → `404` = supprimée). **Démarrez les consommateurs
(qui créent leurs queues) avant de publier** : un message publié sans queue liée est perdu.

### 4.3 Comment consommer (côté MS2 / MS3 / MS4 / MS5 / MS7)

Exemple de configuration Spring (adaptez le nom de la queue à votre service) :

```java
@Configuration
public class MsXLocationRabbitConfig {

    public static final String EXCHANGE = "skycast.events";
    public static final String MY_QUEUE = "msx.location-deleted.queue"; // une queue durable par service, jamais partagée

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
@RabbitListener(queues = "msx.location-deleted.queue")
public void onLocationDeleted(LocationDeletedEvent event) {
    // event.cityId() / event.villeId() / event.cityName() / event.occurredAt()
}

public record LocationDeletedEvent(Long cityId, String villeId, String cityName, java.time.Instant occurredAt) {}

public record CityStoredEvent(
        Long cityId, String villeId, String cityName, java.time.Instant occurredAt,
        Long openMeteoId, String name,
        String countryCode, String timezone,
        java.math.BigDecimal latitude, java.math.BigDecimal longitude) {}
```

Notes :
- Utilisez un converter JSON (`Jackson2JsonMessageConverter` sur Boot 3,
  `JacksonJsonMessageConverter` sur Boot 4). Ne lisez pas le corps comme un `String` brut : si un
  service recevait encore `new String(body)` (ex. ancien `irrigation-service`), il doit maintenant
  **parser le JSON** et lire `villeId` / `cityId`.
- `@JsonIgnoreProperties(ignoreUnknown = true)` sur vos records ; ne dépendez jamais du nom de
  classe Java de l'émetteur.
- Configurez `spring.rabbitmq.listener.simple.default-requeue-rejected=false` (et
  `factory.setDefaultRequeueRejected(false)` si vous créez votre propre
  `SimpleRabbitListenerContainerFactory`) : un message invalide est rejeté sans boucle.
- Les événements peuvent être livrés/rejoués : rendez votre traitement **idempotent** (par
  `cityId` / `villeId`), pas de crash si la ville est déjà supprimée/mise à jour.

### 4.4 Réponse MS5 → MS1 (`notification.processed`)

MS1 consomme la réponse de MS5 sur **sa propre queue** `location.notifications`, déjà liée à
`skycast.events` avec la routing key `notification.processed`. **Ne déclarez pas cette queue.**

Côté MS5, après avoir traité un `LocationDeleted` :

```java
rabbitTemplate.convertAndSend("skycast.events", "notification.processed", replyPayload);
```

Payload JSON attendu (champs inconnus ignorés) :

```json
{"cityId":6,"villeId":"6","status":"processed","occurredAt":"2026-12-19T23:00:00Z"}
```

| Champ | Type | Notes |
|---|---|---|
| `cityId` | Long | id de la ville supprimée |
| `villeId` | String | même valeur que `cityId` en texte |
| `status` | String | statut du traitement côté MS5 (ex. `"processed"`) |
| `occurredAt` | Instant (ISO-8601 UTC) | date/heure du traitement |

Le traitement MS1 est une simple journalisation (idempotent) ; un message invalide est rejeté sans
être remis dans la queue.

### 4.4 bis Alertes MS5 → MS1 (`alert.issued` / `alert.cancelled`)

MS5 publie le cycle de vie des alertes par ville sur `skycast.events` ; MS1 crée **ses propres
queues durables** `location.alerts.issued` (binding `alert.issued`) et `location.alerts.cancelled`
(binding `alert.cancelled`). MS1 maintient la table `city_alerts` (migration
`V4__create_city_alerts.sql`, clé `alert_id` = id MS5, FK `city_id → cities(id) ON DELETE CASCADE`)
et l'expose via `GET /cities/{cityId}/alerts`.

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

- Obligatoires : `alertId`, référence ville (`cityId` et/ou `villeId` numérique), `occurredAt`,
  et `alertType` / `severity` pour `alert.issued`. Ville inconnue ou message invalide → rejeté
  sans requeue (`default-requeue-rejected=false`).
- Idempotent : upsert par `alertId` ; `occurredAt` fait foi (un événement plus ancien que l'état
  stocké est ignoré) ; un `alert.cancelled` reçu avant l'issue stocke une annulation qui bloque
  un ancien `alert.issued` rejoué. Champs inconnus ignorés.
- Réponse `GET /cities/6/alerts` : `alertId`, `cityId`, `villeId` (même id en texte), `cityName`
  (nom du catalogue MS1), `alertType`, `severity`, `title`, `message`, `occurredAt`, `status`
  (`ACTIVE`). Après `alert.cancelled`, la liste ne contient plus l'alerte.
- Endpoint public (sans token), déjà couvert par `GET /cities/**` dans `SecurityConfig` et le
  Gateway ; aucun nouveau droit requis.
- Contrat producteur MS5 complet (code + procédure de test) :
  `MS5_ALERTS_TO_MS1_CONTRACT.md`.

### 4.5 Tester RabbitMQ

1. RabbitMQ + MS1 démarrés. UI `http://localhost:15672` → **Exchanges** : `skycast.events`
   (type `topic`, `D` durable) existe.
2. **Queues and Streams → Add a new queue** : créez votre queue de test, par ex. `test.ms2`
   (`Durable`).
3. **Exchanges → `skycast.events` → Bindings → Add binding** :
   - To queue : `test.ms2`
   - Routing key : `location.deleted`
4. Créez puis supprimez une ville de test via MS1 direct (`8081`) avec un token admin Keycloak
   (voir §3.4).
5. **Queues → `test.ms2` → Get messages** (choisir une Ack mode qui garde le message) : vous devez
   voir
   ```json
   {"cityId":12,"villeId":"12","cityName":"Test MS2 City","occurredAt":"2026-12-19T21:58:12.574863900Z"}
   ```
   avec `content_type: application/json`, `exchange: skycast.events`, `routing_key: location.deleted`.
   Si vous avez aussi lié `location.city.stored`, vous verrez d'abord l'événement de création
   (`cityName`, `occurredAt`, `villeId` = `"12"`).
6. Test négatif : `docker compose stop rabbitmq` → supprimez une autre ville → `204` + `WARN`
   dans les logs MS1 ; puis `docker compose start rabbitmq`.

### 4.6 Si vous utilisez un autre langage / une autre version Spring

- Exchange : `skycast.events`, type `topic`, durable, auto-delete `false`.
- Queue : durable, de votre côté, liée avec la routing key `location.deleted` (et/ou
  `location.city.stored`).
- Message : JSON UTF-8, `content_type=application/json`, body exactement comme les exemples §4.2.
- Ne publiez rien sur `location.events` (ancien exchange abandonné) : tout passe par
  `skycast.events`.

---

## 5. Sécurité Keycloak

- MS1 est un **resource server OAuth2** pour le realm Keycloak **`SkyCast`**.
- Mapping des rôles : `realm_access.roles` / `resource_access.*.roles` → `ROLE_USER` /
  `ROLE_ADMIN` (`KeycloakJwtConverter`).
- Clients existants dans `keycloak/realm-export.json` : `skycast-frontend` (front, PKCE),
  `skycast-postman` (tests API), `gateway`, `irrigation-service`, etc.
- Le fichier `keycloak/realm-export.json` reste la référence commune (pas de secrets ni
  d'utilisateurs dedans) ; chacun crée ses utilisateurs de test dans son Keycloak local avec les
  rôles `user` et/ou `admin`.

| Accès | Règle | Résultat |
|---|---|---|
| `GET /cities/**`, `/locations/**`, `/api/locations/**` (hors restrictions) | public | `200` sans token |
| `GET /cities/{cityId}/restrictions` | rôle `user` ou `admin` | `401` sans token, `403` sans rôle, `200` sinon |
| `/admin/**` | rôle `admin` | `401` sans token, `403` avec token `user`, `200/201/204` avec `admin` |
| `GET /actuator/health`, `/actuator/health/**`, `/actuator/info` | public | `200` |

**Keycloak et Docker :** les tokens émis par le Keycloak installé sur Windows (`8080`) sont
**refusés** par les conteneurs qui attendent ceux du Keycloak exposé sur **`8180`**. En local sans
conteneur MS1, on peut utiliser `8080` (défaut `application.properties`) ; en conteneur / compose
commun, utiliser `8180` et adapter `KEYCLOAK_ISSUER_URI` / `KEYCLOAK_JWK_SET_URI`.

Exemple d'obtention de token admin pour tester (remplacer les identifiants par un utilisateur
créé dans votre Keycloak) :

```powershell
$token = (Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8180/realms/SkyCast/protocol/openid-connect/token" `
  -ContentType "application/x-www-form-urlencoded" `
  -Body "grant_type=password&client_id=skycast-postman&username=<admin>&password=<password>").access_token
$headers = @{ Authorization = "Bearer $token" }
Invoke-RestMethod "http://localhost:8081/admin/countries" -Headers $headers
```

---

## 6. Qui fait quoi (résumé par microservice)

| Service | Synchrone (REST) | Asynchrone (RabbitMQ) |
|---|---|---|
| **MS2** | `GET /cities?name=` ou `GET /cities/{cityId}` ; stocke l'id numérique (`villeId` = même valeur en texte) et `villeNom` | Écoute `location.deleted` → `villeId` (String numérique) ; éventuellement `location.city.stored`. Expose `GET /api/irrigation/restrictions/actives?villeId=` appelé par MS1 via Feign |
| **MS3** | `GET /cities/{cityId}` (canonique, plus `/locations/...`) | Écoute `location.deleted` → `villeId` (String numérique) ; range ses données sous l'id MS1 |
| **MS4** | `GET /cities/{cityId}` (canonique, plus `/api/locations/...`) pour vérifier l'existence ; stocke `id` comme `locationId` | Écoute `location.deleted` → `cityId` (Long) : supprimer favoris + vider `defaultLocationId` |
| **MS5** | — (ou `/cities/{cityId}` pour le texte d'une notification) | Écoute `location.deleted` ; publie `notification.processed` sur `skycast.events` avec `cityId`, `villeId`, `status`, `occurredAt`. Publie aussi `alert.issued` / `alert.cancelled` (alertes par ville) consommés par MS1 (`GET /cities/{cityId}/alerts`) |
| **MS7** | selon besoin : `/cities`, `/cities/nearby`, `/cities/{cityId}` | Crée sa queue, lie `location.deleted` et/ou `location.city.stored` (lecture seule) |
| **Frontend / Admin** | `/cities`, `/cities/{cityId}`, `/cities/{cityId}/alerts`, `/cities/{cityId}/restrictions`, `/admin/**` | — |

---

## 7. Catalogue de départ (données seed)

Pays : `Tunisie (TN)` (id 1), `France (FR)` (id 2).
Fuseaux : `Africa/Tunis` (id 1), `Europe/Paris` (id 2).

| Ville | Ancien slug (`ville_id`) | Pays | Fuseau |
|---|---|---|---|
| Tunis | `tunis` | TN | Africa/Tunis |
| Sousse | `sousse` | TN | Africa/Tunis |
| Sfax | `sfax` | TN | Africa/Tunis |
| Monastir | `monastir` | TN | Africa/Tunis |
| La Marsa | `la-marsa` | TN | Africa/Tunis |
| Ariana | `ariana` | TN | Africa/Tunis |
| Paris | `paris` | FR | Europe/Paris |

⚠️ Les `id` numériques dépendent de la base (ne pas les coder en dur). Les slugs ci-dessus sont
d'anciens slugs de compatibilité REST uniquement (`/cities/by-ville/{slug}`, `/locations/{slug}`
legacy) : ne pas les utiliser comme identifiant projet.

---

## 8. Vérifications finales & tests

État vérifié sur la version finale :

- `Backend/location-service` : **90/90 tests** Maven passent (`.\mvnw.cmd test`).
- `Frontend` : **33/33 tests** passent (`ng test --watch=false`), build production OK.
- `docker build -t skycast-ms1:1.0 .` OK ; conteneur démarre, healthcheck `healthy`.
- CRUD admin vérifié via conteneur : création/modification/suppression pays, fuseau, ville ;
  `409` doublon / suppression en cours d'utilisation ; `204` suppression ; `404` après suppression ;
  `401` sans token sur `/admin/**`.
- `GET /actuator/health` → `{"status":"UP"}`.
- Événements `location.deleted` / `location.city.stored` publiés après commit (vérifiés par les
  tests et la procédure §4.5).

Smoke test local rapide :

```powershell
# 1) Santé
Invoke-RestMethod "http://localhost:8081/actuator/health"

# 2) Lecture publique
Invoke-RestMethod "http://localhost:8081/cities?name=Tunis"

# 3) Admin (token admin requis)
Invoke-RestMethod "http://localhost:8081/admin/countries" -Headers $headers

# 4) Restrictions (token user/admin + MS2 + Eureka requis)
Invoke-RestMethod "http://localhost:8081/cities/1/restrictions" -Headers $headers

# 5) Alertes actives d'une ville (miroir MS5, public)
Invoke-RestMethod "http://localhost:8081/cities/6/alerts"
```

Test du flux MS5 → MS1 : publier `alert.issued` sur l'exchange `skycast.events` (UI RabbitMQ,
`content_type=application/json`), vérifier `GET /cities/{cityId}/alerts`, puis publier
`alert.cancelled` et vérifier que la liste redevient vide (procédure détaillée :
`MS5_ALERTS_TO_MS1_CONTRACT.md` §6).

---

## 9. Checklist d'intégration

### Pour chaque service consommateur (MS2/MS3/MS4/MS5/MS7)

- [ ] Ne pas se connecter à la base PostgreSQL de MS1 ; passer par REST + RabbitMQ.
- [ ] Déclarer **sa propre queue durable** et la lier à `skycast.events` (`location.deleted` et/ou
      `location.city.stored`). Ne jamais déclarer `location.notifications` (queue de MS1).
- [ ] Utiliser un converter JSON (pas de lecture String brute) ; records avec les champs du
      contrat §4.2 et `@JsonIgnoreProperties(ignoreUnknown = true)` ; ne pas dépendre du nom de
      classe Java de l'émetteur ; `default-requeue-rejected=false`.
- [ ] Identifiant projet = `cityId` (Long) / `villeId` (même valeur en String numérique). Ne pas
      utiliser l'ancien slug REST. MS2 stocke aussi `villeNom` ; MS3 range sous l'id MS1.
- [ ] Gérer l'idempotence et le cas « événement manqué » (vérifier via REST `GET /cities/{cityId}`).
- [ ] Appeler MS1 via le Gateway `http://localhost:8085` (ou directement `http://localhost:8081`).
      Ne pas écraser les routes FAVORITES / IRRIGATION / LOCATION de `Backend/Getway`.
- [ ] Vérifier avec la procédure §4.5 qu'un `location.deleted` arrive bien dans votre queue de test.

### Pour l'intégrateur / le compose commun

- [ ] Fusionner `Backend/location-service/docker-compose.ms1.yml` (service `ms1` + `ms1-postgres`
      + volume `ms1-pgdata`). Ne pas modifier les fichiers MS1 à la place de leur propriétaire.
- [ ] Remplacer `your-dockerhub-account/skycast-ms1:1.0` par le tag public réel
      `<compte-dockerhub>/skycast-ms1:1.0` (et pousser l'image).
- [ ] Vérifier que le port hôte `8081` est libre pour MS1 et que la base MS1 est bien dédiée.
- [ ] Ajouter au Gateway la route `LOCATION` et le `permitAll` des GET publics MS1 (§1.3).
- [ ] Fournir à MS1 `KEYCLOAK_ISSUER_URI` et `KEYCLOAK_JWK_SET_URI` correspondant au Keycloak
      `8180` du compose commun ; ne pas utiliser les tokens du Keycloak Windows `8080`.
- [ ] Vérifier que `.env` n'est jamais commité ; seul `.env.example` (valeurs fictives) est versionné.

---

## 10. Points d'attention / limites connues

1. **`villeId` a deux significations** : slug REST legacy (`sfax`) vs id numérique texte dans les
   événements (`"6"`). Toujours lire la bonne colonne / le bon champ selon le canal.
2. **Alias legacy** `/locations/{villeId}` (MS3) et `/api/locations/cities/{cityId}` (MS4) sont
   conservés temporairement pour compatibilité ; migrer vers `GET /cities/{cityId}`.
3. **Pas d'Outbox RabbitMQ** : si RabbitMQ est éteint, l'opération HTTP réussit et l'événement est
   perdu (WARN dans les logs MS1). Se resynchroniser via REST en cas de doute.
4. **Recherche `/cities?name=`** peut créer des villes (import Open-Meteo jusqu'à 5) quand aucun
   résultat local n'existe ; `502` si Open-Meteo est indisponible.
5. **Restrictions** : `/cities/{cityId}/restrictions` dépend de MS2 + Eureka + Keycloak ; renvoie
   `503` si MS2 est arrêté, `404` si la ville n'existe pas dans MS1, `401/403` si le token est
   refusé.
6. **Pagination admin** : taille max `100` (`spring.data.web.pageable.max-page-size=100`).
7. **Docker / Keycloak** : les conteneurs attendent les tokens du Keycloak `8180` ; ceux du
   Keycloak Windows `8080` sont refusés. Le tag d'image est un placeholder tant que le compte
   Docker Hub réel n'est pas renseigné.
8. **Gateway** : la route `LOCATION` et les `permitAll` GET publics MS1 doivent être présents dans
   le Gateway partagé (voir §1.3) ; sinon passer par `http://localhost:8081` en attendant.

---

## 11. Références dans le dépôt

- Service MS1 : `Backend/location-service/`
- README technique MS1 : `Backend/location-service/README.md`
- Events RabbitMQ (doc détaillée) : `Backend/location-service/RABBITMQ_EVENTS.md`
- Contrat consommateurs précédent (conservé pour historique) :
  `Backend/location-service/MS1_CONSUMER_CONTRACT.md`
- Docker : `Backend/location-service/Dockerfile`, `.dockerignore`, `.env.example`,
  `docker-compose.ms1.yml`
- Keycloak (référence commune) : `keycloak/realm-export.json`
