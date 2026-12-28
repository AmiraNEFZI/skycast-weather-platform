# SkyCast - Docker Compose

Tout tourne dans des conteneurs : MS1, MS2, MS3, MS4, MS5, MS6, MS7, PostgreSQL (MS1), MySQL (MS2), MongoDB (MS4), MongoDB dedie (MS3), PostgreSQL (MS5), PostgreSQL (MS7), InfluxDB (MS6), RabbitMQ, Keycloak, Eureka, Gateway et Frontend.

## 1. Preparation

Copier le modele et remplacer les mots de passe (lettres/chiffres uniquement, pas de `@ : / $`) :

```bash
cp .env.example .env
```

Renseigner aussi `MS5_DB_USERNAME`/`MS5_DB_PASSWORD` (profil `ms5`) et `MS7_DB_USERNAME`/`MS7_DB_PASSWORD` (profil `ms7`) dans `.env`. Si les identifiants MS5 sont absents, le compose retombe sur ceux de PostgreSQL MS1 pour ne pas casser les anciens `.env`.

Pour le profil `ms6`, renseigner `INFLUXDB_ADMIN_USERNAME`, `INFLUXDB_ADMIN_PASSWORD`, `INFLUXDB_ORG`, `INFLUXDB_BUCKET` et `INFLUXDB_TOKEN` (token d'API InfluxDB). Options du planificateur : `MS6_SCHEDULER_ENABLED`, `MS6_SCHEDULER_CRON`, `MS6_SCHEDULER_CITY_IDS`.

Pour le profil `ms7`, renseigner `MS7_DB_USERNAME` et `MS7_DB_PASSWORD` dans `.env` (si absents, le compose retombe sur l'utilisateur `weather_user` et le mot de passe PostgreSQL de MS1). `MS7_POSTGRES_PORT` (defaut `5434`) et `MS7_MS1_VERIFICATION_ENABLED` (defaut `true`) sont optionnels.

Si le port `8080` est deja pris sur votre machine (par exemple par Oracle XE), mettre dans `.env` :

```bash
KEYCLOAK_HTTP_PORT=8180
```

Les service, la Gateway, le Frontend et les scripts de test lisent cette valeur.

## 2. Phase 1 : Ahmed (MS1) + Amira (MS2)

```bash
docker compose --profile amira up -d --build
```

Conteneurs lances : `postgres`, `mysql`, `rabbitmq`, `keycloak`, `eureka-server`, `ms1-location`, `ms2-irrigation`, `api-gateway`, `frontend`.

Creer les utilisateurs de test Keycloak (une seule fois, ils restent dans le volume) :

```bash
docker compose exec keycloak bash /opt/keycloak/creer-utilisateurs-test.sh
```

Tester MS1 + MS2 (health, securite Keycloak, MS1 -> MS2 synchrone, MS1 -> MS2 asynchrone `location.deleted`) :

```bash
bash docker/tester-ms1-ms2.sh
```

## 3. Phase 2 : Ahmed (MS1) + Yassmin (MS4)

Fermer Amira (MS2 + MySQL) :

```bash
docker compose --profile amira down
```

Puis lancer Yassmin (MS1 + MS4 + MongoDB) :

```bash
docker compose --profile yassmin up -d --build
```

Tester MS1 + MS4 (favoris, preferences, Gateway, Feign MS4 -> MS1, RabbitMQ `location.deleted`) :

```bash
bash docker/tester-ms4.sh
```

## 4. MS3 : previsions meteo (profil ms3)

Le profil `ms3` lance `mongodb-ms3` (port hote `27019`) et `ms3-forecast` (port `8033`). MS3 appelle MS1 via Eureka, stocke les previsions dans sa base MongoDB dediee et publie `previsions.actualisees` sur `skycast.events`.

```bash
docker compose --profile ms3 up -d --build
```

Options utiles dans `.env` : `MS3_AUTO_SYNC=true` (synchronisation Open-Meteo au demarrage) et `MS3_SCHEDULER_ENABLED=true` (synchronisation periodique).

## 5. Phase 3 : MS5 (notifications et alertes)

Le profil `ms5` lance `postgres-ms5`, `ms5-notifications` et le conteneur d'initialisation `rabbitmq-policies` qui installe automatiquement les politiques DLQ/retention RabbitMQ de MS5.

```bash
docker compose --profile ms5 --profile ms3 up -d --build
```

Comportement par defaut du profil : `SPRING_PROFILES_ACTIVE=local,forecast-rest`. Le mode `forecast-rest` lit les previsions horaires du MS3 `forecast-service` via Eureka (`/api/forecasts/horaires/{villeId}`) lorsqu'il recoit `previsions.actualisees`. Quand les deux profils sont actifs, MS5 attend que MS3 soit sain avant de demarrer. Pour tester le consommateur de previsions avec la fixture synthetique de la ville 1, sans MS3 :

```bash
MS5_SPRING_PROFILES_ACTIVE=local,forecast-fixtures docker compose --profile ms5 up -d --build
```

A noter : `previsions.actualisees` est produit par MS3, `air-quality.updated` par MS6 et `favorite.added` / les evenements `irrigation.*` par MS4/MS2.

## 6. MS6 : qualite de l'air et UV (profil ms6)

Le profil `ms6` lance `influxdb` (port hote `8088`, volume `influxdb-data`) et `ms6-air-quality` (port `8086`). MS6 lit les coordonnees des villes via MS1 (Eureka), interroge Open-Meteo, stocke les releves dans InfluxDB et publie `air-quality.updated` sur `skycast.events`.

```bash
docker compose --profile ms3 --profile ms5 --profile ms6 up -d --build
```

MS5 consomme cette routing key via la queue durable `ms5.air-quality-updated.queue` et cree les notifications d'alerte AQI/UV correspondantes. Si le profil `ms5` n'est pas actif, MS6 publie quand meme sur l'exchange. Seul le profil `ms6` peut aussi etre lance : `docker compose --profile ms6 up -d --build` (InfluxDB + MS6 ; les routes publiques Gateway necessitent aussi le profil de base).

Routes publiques via la Gateway : `GET /api/air-quality/current/{villeId}`, `GET /api/air-quality/current/{villeId}/auto`, `GET /api/air-quality/history/{villeId}?hours=24` et `GET /api/air-quality/average/{villeId}`. Les ecritures/synchronisations (`POST /api/air-quality/releves`, `PUT/DELETE /api/air-quality/releves/...`, `POST /api/air-quality/sync/{villeId}`, `POST /api/air-quality/history/{villeId}/import`) necessitent un jeton Keycloak avec le role `admin`.

## 7. MS7 : historique meteo et analyse climatique (profil ms7)

Le profil `ms7` lance `postgres-ms7` (base `skycast_history`, port hote `${MS7_POSTGRES_PORT:-5434}`, volume `ms7-postgres-data`) et `ms7-history` (port `9087`, nom Eureka `weather-history-service`). MS7 lit les villes et leurs coordonnees via MS1 (Eureka), importe l'historique depuis Open-Meteo Archive, stocke les observations dans PostgreSQL, interroge la meteo actuelle via MS3 si le profil `ms3` est actif et consomme `location.deleted` via la queue durable `history.location.deleted.queue`.

```bash
docker compose --profile ms7 up -d --build
```

Routes via la Gateway : `GET /api/history/**` (jeton utilisateur requis), `POST/PUT/DELETE /api/history/**` (role `admin` requis). Exemples : `GET /api/history/cities/{villeId}/temperatures?from=2024-01-01&to=2024-12-31`, `GET /api/history/cities/{villeId}/stats?...`, `GET /api/history/cities/{villeId}/evolution?...&granularite=MONTH`, `GET /api/history/cities/{villeId}/climate-normals?...`, `GET /api/history/cities/{villeId}/records`, `GET /api/history/cities/{villeId}/indicators?...`, `GET /api/history/cities/{villeId}/export.csv`, `GET /api/history/imports?villeId=...`, `POST /api/history/import`, `POST /api/history/cities/{villeId}/sync-current` et `GET /api/history/cities/{villeId}/vs-current` (meteo actuelle via MS3 si le profil `ms3` est actif).

## 8. Tout lancer en meme temps (les 7 MS)

Le profil `all` active tous les microservices et toutes les bases :

```bash
docker compose --profile all up -d --build
```

Equivalent avec les profils explicites (compatible avec les phases individuelles) :

```bash
docker compose --profile amira --profile yassmin --profile ms3 --profile ms5 --profile ms6 --profile ms7 up -d --build
```

Les volumes (`postgres-data`, `mysql-data`, `mongo-data`, `ms3-mongo-data`, `ms5-postgres-data`, `ms7-postgres-data`, `influxdb-data`, `keycloak-data`) sont conserves entre les phases. Pour repartir de zero :

```bash
docker compose --profile all down -v
# ou avec les profils explicites :
docker compose --profile amira --profile yassmin --profile ms3 --profile ms5 --profile ms6 --profile ms7 down -v
```

## URLs utiles

| Service | URL |
| --- | --- |
| Frontend | http://localhost:4200 |
| Keycloak | http://localhost:8080 (ou `KEYCLOAK_HTTP_PORT`) |
| Gateway | http://localhost:8085 |
| MS1 | http://localhost:8081 |
| MS2 | http://localhost:9082 |
| MS3 | http://localhost:8033 |
| MS4 | http://localhost:8084/api |
| MS5 | http://localhost:8095 |
| MS6 | http://localhost:8086 |
| MS7 | http://localhost:9087 |
| InfluxDB | http://localhost:8088 |
| Eureka | http://localhost:8761 |
| RabbitMQ management | http://localhost:15673 (`RABBITMQ_DEFAULT_USER` / `RABBITMQ_DEFAULT_PASS`) |
