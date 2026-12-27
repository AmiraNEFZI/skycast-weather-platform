# MS6 - Air Quality & UV Service

Microservice SkyCast charge de recuperer, stocker et exposer les indicateurs de qualite de l'air et l'indice UV.

## Technologies

- Java 17 et Spring Boot
- InfluxDB 2
- Open-Meteo
- Eureka et OpenFeign
- RabbitMQ
- Keycloak et Spring Security
- SpringDoc / Swagger

## Fonctionnement

1. MS1 fournit les coordonnees de la ville.
2. MS6 recupere les donnees aupres d'Open-Meteo.
3. MS6 enregistre les releves dans InfluxDB.
4. Le frontend consulte MS6 via l'API Gateway.
5. MS6 publie les nouvelles mesures sur RabbitMQ pour MS5.

Les donnees Open-Meteo sont issues de modeles : elles ne correspondent pas necessairement a des mesures directes de capteurs locaux.

## Demarrage local

Depuis le dossier `Backend/air-quality-uv-service`, definir les variables d'environnement dans le terminal PowerShell :

```powershell
$env:INFLUXDB_TOKEN="TON_TOKEN_INFLUXDB"
$env:INFLUXDB_URL="http://localhost:8088"
$env:INFLUXDB_ORG="skycast"
$env:INFLUXDB_BUCKET="air_quality_uv"
```

Puis demarrer :

```powershell
.\mvnw.cmd spring-boot:run
```

MS6 ecoute par defaut sur le port **8086**. Ne pas enregistrer le token dans Git.

### Services utilises

| Service | Variable | Valeur locale par defaut |
|---|---|---|
| Eureka | `EUREKA_URL` | `http://localhost:8761/eureka/` |
| MS1 | decouvert via Eureka sous le nom `ms1` | - |
| InfluxDB | `INFLUXDB_URL` | `http://localhost:8088` |
| Keycloak | `KEYCLOAK_ISSUER_URI` / `KEYCLOAK_JWK_SET_URI` | `http://localhost:8080/realms/SkyCast` |
| Gateway | - | `http://localhost:8085` |
| RabbitMQ | `RABBITMQ_HOST` / `RABBITMQ_PORT` / `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `localhost:5672` (`guest`/`guest`) |
| Open-Meteo | `OPENMETEO_AIR_QUALITY_URL` | `https://air-quality-api.open-meteo.com/v1/air-quality` |

Toutes ces valeurs sont surchargeables par variables d'environnement dans `application.properties`.

## API principale

| Methode | Route | Acces |
|---|---|---|
| GET | `/api/air-quality/current/{villeId}` | Public |
| GET | `/api/air-quality/current/{villeId}/auto` | Public |
| GET | `/api/air-quality/history/{villeId}?hours=24` | Public |
| GET | `/api/air-quality/average/{villeId}` | Public |
| POST | `/api/air-quality/releves` | ADMIN |
| PUT | `/api/air-quality/releves/{villeId}/{timestamp}` | ADMIN |
| DELETE | `/api/air-quality/releves/{villeId}/{timestamp}` | ADMIN |
| POST | `/api/air-quality/sync/{villeId}` | ADMIN |
| POST | `/api/air-quality/history/{villeId}/import` | ADMIN |

`villeId` dans ces routes correspond a l'**ID numerique de la ville dans MS1**, et non a son slug textuel (`tunis`, `sfax`, etc.).

Via la Gateway (`http://localhost:8085`), les routes ci-dessus sont exposees sous `/api/air-quality/**`. Les lectures publiques (`GET current/history/average`) restent sans jeton ; les ecritures et synchronisations necessitent un jeton Keycloak avec le role `admin`.

## Historique

La route `/history` accepte une periode de **1 a 720 heures**. Le frontend utilise 24 heures et 168 heures.

Lorsqu'une ville n'a pas d'import historique recent, MS6 tente de recuperer les donnees horaires des 7 derniers jours aupres d'Open-Meteo. Un import reussi est considere comme recent pendant 24 heures.

Les valeurs indisponibles peuvent etre absentes : le nombre de points n'est donc pas garanti. La premiere consultation peut prendre plus de temps.

En cas d'indisponibilite temporaire de MS1 ou d'Open-Meteo, MS6 peut retourner les releves locaux disponibles. Si aucun releve local n'est disponible, il retourne une erreur `503`. Le frontend ne signale pas encore explicitement que les donnees proviennent de ce fallback.

### Stockage et suppressions

- `air_quality` : releves actuels et corrections manuelles.
- `air_quality_history` : releves horaires importes.
- `air_quality_deleted` : traces permettant de masquer les heures supprimees.
- `air_quality_import_status` : traces d'imports termines.

Pour une meme ville et un meme timestamp, le releve present dans `air_quality` est prioritaire dans l'historique fusionne.

Le bucket configurable (`INFLUXDB_BUCKET`, `air_quality_uv` par defaut) est cree localement avec une retention de 30 jours. Les traces de suppression ne sont donc pas permanentes. Les ecritures et suppressions multiples ne sont pas transactionnelles ; les echecs partiels et les ecritures simultanees restent a traiter.

Le verrou d'import actuel concerne une seule instance MS6. Plusieurs instances peuvent lancer un import en parallele.

## Scheduler

Variables d'environnement :

```properties
AIR_QUALITY_SCHEDULER_ENABLED=true
AIR_QUALITY_SCHEDULER_CRON=0 5 * * * *
AIR_QUALITY_SCHEDULER_CITY_IDS=1
```

Cette configuration synchronise la ville d'ID `1` a la cinquieme minute de chaque heure (timezone UTC). Elle ne synchronise pas automatiquement toutes les villes du catalogue. `AIR_QUALITY_SCHEDULER_CITY_IDS` accepte plusieurs IDs separes par des virgules.

L'import historique a la demande et la synchronisation planifiee sont deux mecanismes distincts.

## RabbitMQ

A chaque synchronisation Open-Meteo reussie, MS6 publie un evenement JSON (UTF-8, `content-type: application/json`) sur l'exchange partage du projet :

- Exchange durable : `skycast.events` (topic, declare par MS6 s'il n'existe pas deja)
- Routing key : `air-quality.updated`
- Queue consommee par MS5 : `ms5.air-quality-updated.queue`
- Contrat : `eventId`, `localisationId`, `observeLe` (ISO-8601), `usAqi`, `pm25`, `pm10`, `uvIndex`

MS5 cree et lie sa propre queue au demarrage. Si le profil `ms5` n'est pas actif, l'evenement est publie dans l'exchange sans consommateur ; MS6 demarre quand meme.

## Documentation API

Swagger UI, lorsque MS6 est demarre :

```text
http://localhost:8086/swagger-ui/index.html
```

Via la Gateway, le document OpenAPI est expose sous `/air-quality/v3/api-docs`.

## Tests

Depuis le dossier MS6 :

```powershell
.\mvnw.cmd test
```

Par defaut, les tests unitaires et le test de contexte sont hermetiques : Open-Meteo est simule par un serveur HTTP local et aucun service externe n'est requis.

Les tests d'integration InfluxDB/Open-Meteo reels sont desactives sauf si `MS6_INTEGRATION_TESTS=true` est defini, avec un InfluxDB accessible sur `http://localhost:8088` et `INFLUXDB_TOKEN` renseigne.

## Docker

Depuis la racine du depot, avec le profil `ms6` :

```powershell
docker compose --profile ms6 up -d --build
```

Le profil `ms6` lance :

- `influxdb` (`influxdb:2.7-alpine`, port hote `8088`, volume `influxdb-data`) initialise avec `INFLUXDB_ADMIN_USERNAME`, `INFLUXDB_ADMIN_PASSWORD`, `INFLUXDB_ORG`, `INFLUXDB_BUCKET` et `INFLUXDB_TOKEN` ;
- `ms6-air-quality` (port hote `8086`), qui attend InfluxDB, RabbitMQ, Eureka, Keycloak et MS1 sains, et attend MS5 sain uniquement si le profil `ms5` est active.

L'image est construite par `Backend/air-quality-uv-service/Dockerfile` (build Maven puis runtime `eclipse-temurin:17-jre-alpine`). En conteneur, les URL internes sont `http://influxdb:8086`, `http://eureka-server:8761/eureka/`, `rabbitmq:5672`, `http://keycloak:8080/realms/SkyCast/protocol/openid-connect/certs` et `http://ms1:8081` (via Eureka). L'issuer JWT reste l'URL publique de Keycloak (`http://localhost:<KEYCLOAK_HTTP_PORT>/realms/SkyCast`) pour correspondre au claim `iss` des jetons emis par le navigateur.
