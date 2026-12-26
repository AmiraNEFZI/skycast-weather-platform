# MS7 - Guide d'intégration pour Ahmed

## Route Gateway configurée

La route MS7 est configurée dans `Backend/Getway/Getway/src/main/resources/application.properties` :

```properties
# MS7 - Weather History & Climate Analytics
spring.cloud.gateway.routes[3].id=HISTORY
spring.cloud.gateway.routes[3].uri=lb://weather-history-service
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/history/**
```

**Sécurité recommandée** :
- GET `/api/history/**` → utilisateur authentifié
- POST/PUT/DELETE `/api/history/**` → rôle admin

## Dépendances

### Services requis
1. **PostgreSQL** : Base `skycast_history` (déjà créée)
2. **Eureka** : Découverte de services (MS1, MS3)
3. **RabbitMQ** : Exchange `skycast.events`, queue `history.location.deleted.queue`
4. **Keycloak** : Realm SkyCast, rôles user/admin
5. **MS1 (location-service)** : Validation villes, récupération lat/lon pour import
6. **MS3 (forecast-service)** : Météo actuelle (endpoint `/api/forecasts/current/{villeId}` - **à confirmer avec Ilef**)

### API externe
- **Open-Meteo Archive** : `https://archive-api.open-meteo.com/v1/archive` (gratuit, sans clé)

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

**Comportement** : MS7 supprime toutes les observations de la ville.

## Points à valider

1. **Avec Ahmed** : Vérifier que la route Gateway est bien ajoutée
2. **Avec Ilef (MS3)** : Confirmer l'endpoint exact pour récupérer la météo actuelle (hypothèse : `/api/forecasts/current/{villeId}`)
