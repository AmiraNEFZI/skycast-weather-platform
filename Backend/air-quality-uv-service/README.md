# MS6 — Air Quality & UV Service

Microservice SkyCast chargé de récupérer, stocker et exposer les indicateurs de qualité de l’air et l’indice UV.

## Technologies

- Java 17 et Spring Boot
- InfluxDB 2
- Open-Meteo
- Eureka et OpenFeign
- RabbitMQ
- Keycloak et Spring Security
- SpringDoc / Swagger

## Fonctionnement

1. MS1 fournit les coordonnées de la ville.
2. MS6 récupère les données auprès d’Open-Meteo.
3. MS6 enregistre les relevés dans InfluxDB.
4. Le frontend consulte MS6 via l’API Gateway.
5. MS6 peut publier les nouvelles mesures sur RabbitMQ pour MS5.

Les données Open-Meteo sont issues de modèles ; elles ne correspondent pas nécessairement à des mesures directes de capteurs locaux.

## Démarrage local

Depuis le dossier `Backend/air-quality-uv-service`, définir le token dans le terminal PowerShell :

```powershell
$env:INFLUXDB_TOKEN="TON_TOKEN_INFLUXDB"
```

Puis démarrer :

```powershell
.\mvnw.cmd spring-boot:run
```

MS6 écoute par défaut sur le port **8086**.

Ne pas enregistrer le token dans Git.

### Services utilisés

| Service | Adresse locale habituelle |
|---|---|
| Eureka | `http://localhost:8761` |
| MS1 | Découvert via Eureka sous le nom `ms1` |
| InfluxDB | `http://localhost:8088` |
| Keycloak | `http://localhost:8080` |
| Gateway | `http://localhost:8085` |
| RabbitMQ | `localhost:5672` |

Ces adresses sont adaptées au développement local. Vérifier `application.properties` pour la configuration effective.

## API principale

| Méthode | Route | Accès |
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

`villeId` dans ces routes correspond à l’**ID numérique de la ville dans MS1**, et non à son slug textuel.

Les routes publiques du tableau sont accessibles selon la configuration de sécurité actuelle. Les opérations administrateur nécessitent un token Keycloak avec le rôle `admin`.

## Historique

La route `/history` accepte une période de **1 à 720 heures**. Le frontend utilise 24 heures et 168 heures.

Lorsqu’une ville n’a pas d’import historique récent, MS6 tente de récupérer les données horaires des 7 derniers jours auprès d’Open-Meteo. Un import réussi est considéré comme récent pendant 24 heures.

Les valeurs indisponibles peuvent être absentes : le nombre de points n’est donc pas garanti. La première consultation peut prendre plus de temps.

En cas d’indisponibilité temporaire de MS1 ou d’Open-Meteo, MS6 peut retourner les relevés locaux disponibles. Si aucun relevé local n’est disponible, il retourne une erreur `503`. Le frontend ne signale pas encore explicitement que les données proviennent de ce fallback.

### Stockage et suppressions

- `air_quality` : relevés actuels et corrections manuelles.
- `air_quality_history` : relevés horaires importés.
- `air_quality_deleted` : traces permettant de masquer les heures supprimées.
- `air_quality_import_status` : traces d’imports terminés.

Pour une même ville et un même timestamp, le relevé présent dans `air_quality` est prioritaire dans l’historique fusionné.

Le bucket est configuré localement avec une rétention de 30 jours. Les traces de suppression ne sont donc pas permanentes. Les écritures et suppressions multiples ne sont pas transactionnelles ; les échecs partiels et les écritures simultanées restent à traiter.

Le verrou d’import actuel concerne une seule instance MS6. Plusieurs instances peuvent lancer un import en parallèle.

## Scheduler

Exemple de configuration actuelle :

```properties
air-quality.scheduler.enabled=true
air-quality.scheduler.cron=0 5 * * * *
air-quality.scheduler.city-ids=1
```

Cette configuration synchronise la ville d’ID `1` à la cinquième minute de chaque heure. Elle ne synchronise pas automatiquement toutes les villes du catalogue. Vérifier le fuseau configuré dans `AirQualityScheduler`.

L’import historique à la demande et la synchronisation planifiée sont deux mécanismes distincts.

## RabbitMQ

MS6 publie les mises à jour AQI/UV vers :

- Exchange : `skycast.exchange`
- Routing key : `air-quality.updated`
- Queue utilisée lors des tests MS5 : `skycast.air-quality.alerts`

La réception et le filtrage d’un doublon ont été testés avec le service MS5 local. La livraison finale des notifications et une déduplication persistante restent à valider avec l’équipe MS5.

## Documentation API

Swagger UI, lorsque MS6 est démarré :

```text
http://localhost:8086/swagger-ui/index.html
```

## Tests

Depuis le dossier MS6 :

```powershell
.\mvnw.cmd test
```

Certains tests utilisent le véritable InfluxDB local et nécessitent `INFLUXDB_TOKEN`. D’autres appellent Open-Meteo et nécessitent Internet. Des tests peuvent écrire des relevés associés à des IDs de villes fictifs dans le bucket configuré.

## Docker

Depuis la racine du dépôt, construire l’image :

```powershell
docker build -t skycast-ms6:1.0 ./Backend/air-quality-uv-service
```

Le Dockerfile produit une image exécutable sur Java 17. Avant de lancer un conteneur, adapter les adresses des services : à l’intérieur d’un conteneur, `localhost` désigne ce conteneur. Vérifier notamment les adresses InfluxDB, Eureka, RabbitMQ et Keycloak ainsi que l’issuer JWT.

L’image et un conteneur MS6 ont été testés localement. Une validation complète de la communication et de la sécurité entre tous les services en environnement Docker reste à faire.