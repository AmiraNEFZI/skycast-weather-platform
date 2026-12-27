# MS7 - Guide d'intégration

## Route Gateway configurée

La route MS7 est configurée dans `Backend/Getway/Getway/src/main/resources/application.properties` :

```properties
# Route 11: MS7 - Weather History & Climate Analytics
spring.cloud.gateway.server.webflux.routes[11].id=HISTORY
spring.cloud.gateway.server.webflux.routes[11].uri=lb://weather-history-analytics-service
spring.cloud.gateway.server.webflux.routes[11].predicates[0]=Path=/api/history/**
```

Dans la stack Docker commune, le service se lance avec :
`docker compose --profile ms7 up -d --build` (ou `--profile all` pour les 7 MS).

**Sécurité recommandée** :
- GET `/api/history/**` → utilisateur authentifié
- POST/PUT/DELETE `/api/history/**` → rôle admin

## Dépendances

### Services requis
1. **PostgreSQL** : Base `skycast_history` (déjà créée)
2. **Eureka** : Découverte de services (MS1, MS3)
3. **RabbitMQ** : Exchange `skycast.events`, queue `ms7.location-deleted.queue`
4. **Keycloak** : Realm SkyCast, rôles user/admin
5. **MS1 (location-service)** : Validation villes, récupération lat/lon pour import
6. **MS3 (forecast-service)** : Météo actuelle (`GET /api/forecasts/actuelle/{villeId}`)

### API externe
- **Open-Meteo Archive** : `https://archive-api.open-meteo.com/v1/archive` (gratuit, sans clé)

## Contrat RabbitMQ

### Événement consommé

**Queue** : `ms7.location-deleted.queue`  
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

**Comportement** : MS7 supprime toutes les observations de la ville.

## Intégration validée

- Route Gateway ajoutée dans la Gateway commune (port 8085).
- Endpoint MS3 confirmé : `GET /api/forecasts/actuelle/{villeId}` (`currentWeather.temperature` → `tempMoy/tempMin/tempMax`).
- Nom Eureka aligné sur le contrat : `weather-history-analytics-service`.
