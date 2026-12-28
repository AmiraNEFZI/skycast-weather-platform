# MS7 - Guide d'intégration pour Ahmed

## Route Gateway configurée

La route MS7 est configurée dans `Backend/Getway/Getway/src/main/resources/application.properties` :

```properties
# Route 11: MS7 Weather History and Climate Analytics: preserve the /api/history prefix used by MS7.
spring.cloud.gateway.server.webflux.routes[11].id=HISTORY
spring.cloud.gateway.server.webflux.routes[11].uri=lb://weather-history-service
spring.cloud.gateway.server.webflux.routes[11].predicates[0]=Path=/api/history/**
```

**Sécurité** (appliquée par la Gateway et par MS7) :
- GET `/api/history/**` → utilisateur authentifié
- POST/PUT/DELETE `/api/history/**` → rôle `admin`

## Dépendances

### Services requis
1. **PostgreSQL** : Base `skycast_history` (volume dédié `ms7-postgres-data`, port hôte `5434` par défaut)
2. **Eureka** : Découverte de services (MS1, MS3)
3. **RabbitMQ** : Exchange `skycast.events`, queue `history.location.deleted.queue`
4. **Keycloak** : Realm SkyCast, rôles user/admin
5. **MS1 (location-service)** : Validation villes, récupération lat/lon pour import (`GET /cities/{cityId}`)
6. **MS3 (forecast-service)** : Météo actuelle (`GET /api/forecasts/actuelle/{villeId}`)

### API externe
- **Open-Meteo Archive** : `https://archive-api.open-meteo.com/v1/archive` (gratuit, sans clé)

## Profil Docker

Dans la stack complète à la racine du dépôt :

```bash
docker compose --profile ms7 up -d --build
```

Le profil `ms7` lance `postgres-ms7` (port hôte `5434`, base `skycast_history`) et
`ms7-history` (port `9087`, nom Eureka `weather-history-service`). Variables `.env` :
`MS7_DB_USERNAME`, `MS7_DB_PASSWORD`, `MS7_POSTGRES_PORT` et `MS7_MS1_VERIFICATION_ENABLED`.
Si `MS7_DB_USERNAME`/`MS7_DB_PASSWORD` sont absents d'un ancien `.env`, le compose retombe
sur l'utilisateur `weather_user` et le mot de passe PostgreSQL de MS1.

## Contrat RabbitMQ

### Événement consommé

**Queue** : `history.location.deleted.queue`  
**Routing key** : `location.deleted`  
**Exchange** : `skycast.events` (topic)

**Payload** (depuis MS1) :
```json
{
  "cityId": 6,
  "villeId": "6",
  "cityName": "Sfax",
  "occurredAt": "2024-12-25T10:30:00Z"
}
```

**Comportement** : MS7 supprime toutes les observations de la ville (idempotent).
