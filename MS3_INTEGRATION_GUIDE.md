# 📘 MS3 (forecast-service) - Guide d'Intégration

**Auteur:** Votre équipe  
**Service:** MS3 - Weather Forecast & Activities Service  
**Version:** 1.0.0  
**Port:** 8033  
**Base de données:** MongoDB (forecast_db)

---

## 🎯 Vue d'Ensemble

MS3 est le microservice central de prévisions météorologiques et de gestion d'activités agricoles. Il:
- Synchronise les prévisions depuis OpenMeteo API
- Gère les activités planifiées (semis, récolte, traitement)
- Calcule les verdicts (recommandé/acceptable/déconseillé)
- Fournit des statistiques temps réel pour le backoffice admin
- Publie des événements RabbitMQ quand les prévisions changent

---

## 📦 Prérequis pour Démarrer MS3

### 1. MongoDB
```bash
# Installer MongoDB Community Edition
# Windows: https://www.mongodb.com/try/download/community
# Ou via Docker:
docker run -d -p 27017:27017 --name mongodb mongo:latest
```

**Configuration par défaut:**
- Host: `localhost:27017`
- Database: `forecast_db`
- Pas d'authentification requise en local

### 2. Keycloak (Realm SkyCast)
MS3 nécessite Keycloak pour l'authentification:

```bash
# Port: 8080
# Realm: SkyCast
# Variables d'environnement:
KEYCLOAK_ISSUER_URI=http://localhost:8080/realms/SkyCast
KEYCLOAK_JWK_SET_URI=http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs
```

**Rôles requis dans Keycloak:**
- `user` - Utilisateurs normaux (agriculteurs, météorologues)
- `admin` - Administrateurs backoffice

### 3. Eureka Server (Optionnel mais Recommandé)
```bash
# Port: 8761
# MS3 s'enregistre automatiquement dans Eureka
EUREKA_URL=http://localhost:8761/eureka
```

### 4. RabbitMQ (Optionnel)
```bash
# Port: 5672
# Pour les événements asynchrones
docker run -d -p 5672:5672 -p 15672:15672 --name rabbitmq rabbitmq:3-management
```

**Configuration par défaut:**
- Exchange: `skycast.events`
- Routing key: `previsions.actualisees`

---

## 🚀 Démarrage Rapide

### Option 1: Avec Maven (Développement)
```bash
cd Backend/forecast-service
mvn clean install -DskipTests
mvn spring-boot:run
```

### Option 2: Avec Docker (Production)
```bash
cd Backend/forecast-service
docker build -t forecast-service .
docker run -p 8033:8033 \
  -e MONGODB_URI=mongodb://host.docker.internal:27017/forecast_db \
  -e KEYCLOAK_ISSUER_URI=http://host.docker.internal:8080/realms/SkyCast \
  forecast-service
```

### Option 3: Rôle Instance (Producer/Consumer)
MS3 peut tourner en mode:
- **Producer:** Synchronise les prévisions depuis OpenMeteo
- **Consumer:** Reçoit les événements RabbitMQ (location-deleted)
- **Both (défaut):** Les deux modes

```bash
# Mode producer seulement
mvn spring-boot:run -Dinstance.role=producer

# Mode consumer seulement
mvn spring-boot:run -Dinstance.role=consumer
```

**Vérification:**
```bash
curl http://localhost:8033/actuator/health
# Réponse: {"status":"UP"}
```

---

## 🔌 Comment Consommer MS3

### 1. Via API Gateway (Recommandé)
```
Frontend → API Gateway (port 8085) → MS3 (port 8033)
```

**URL publique:** `http://localhost:8085/api/forecasts/*`  
**URL publique:** `http://localhost:8085/api/activities/*`  
**URL publique:** `http://localhost:8085/api/admin/*` (admin seulement)

### 2. Via Eureka Discovery (Microservices)
```java
@FeignClient(name = "forecast-service")
public interface ForecastClient {
    @GetMapping("/api/forecasts/quotidiennes/{villeId}")
    List<PrevisionQuotidienneResponse> getPrevisions(@PathVariable String villeId);
}
```

### 3. Direct (Tests locaux)
```bash
curl -H "Authorization: Bearer YOUR_TOKEN" \
     http://localhost:8033/api/forecasts/quotidiennes/1
```

---

## 📡 Endpoints Publics (Utilisateurs)

### Prévisions Quotidiennes
```http
GET /api/forecasts/quotidiennes/{villeId}
GET /api/forecasts/quotidiennes/{villeId}/date/{date}
GET /api/forecasts/quotidiennes/{villeId}/plage?debut=2024-01-01&fin=2024-01-07
```

**Réponse:**
```json
[
  {
    "id": "abc123",
    "villeId": "1",
    "date": "2024-01-15",
    "temperatureMin": 8.5,
    "temperatureMax": 18.2,
    "precipitation": 2.5,
    "ventVitesse": 15.0,
    "humidite": 65,
    "condition": "NUAGEUX",
    "source": "OPEN_METEO",
    "creeLe": "2024-01-14T10:30:00"
  }
]
```

### Prévisions Horaires
```http
GET /api/forecasts/horaires/{villeId}
GET /api/forecasts/horaires/{villeId}/date/{date}
```

### Météo Actuelle
```http
GET /api/forecasts/actuelle/{villeId}
```

**Réponse:**
```json
{
  "villeId": "1",
  "temperature": 15.3,
  "ressenti": 13.8,
  "humidite": 72,
  "precipitation": 0,
  "ventVitesse": 12.5,
  "condition": "ENSOLEILLE",
  "timestamp": "2024-01-14T14:30:00"
}
```

### Activités
```http
GET  /api/activities/mes                      # Mes activités
POST /api/activities                          # Créer activité
GET  /api/activities/{id}                     # Détails
PUT  /api/activities/{id}                     # Modifier
DELETE /api/activities/{id}                   # Supprimer
GET  /api/activities/verdicts/{villeId}/{type}/{date}  # Verdict pour activité
```

**Créer une activité:**
```json
POST /api/activities
{
  "villeId": "1",
  "typeActivite": "SEMIS",
  "dateActivite": "2024-01-20",
  "titre": "Semis de blé parcelle A",
  "commentaire": "Besoin de conditions sèches"
}
```

**Réponse:**
```json
{
  "id": "xyz789",
  "villeId": "1",
  "typeActivite": "SEMIS",
  "dateActivite": "2024-01-20",
  "verdict": "RECOMMANDE",
  "resume": "Conditions excellentes : temps sec, température idéale (12-18°C)",
  "titre": "Semis de blé parcelle A",
  "creeLe": "2024-01-14T14:35:00"
}
```

**Types d'activités disponibles:**
- `SEMIS` - Plantation/semis
- `RECOLTE` - Récolte des cultures
- `TRAITEMENT` - Traitement phytosanitaire
- `IRRIGATION` - Irrigation des cultures
- `LABOUR` - Travail du sol

**Verdicts possibles:**
- `RECOMMANDE` ✅ - Conditions optimales
- `ACCEPTABLE` ⚠️ - Conditions moyennes, vigilance requise
- `DECONSEILLE` ❌ - Conditions défavorables, reporter l'activité

---

## 👨‍💼 Endpoints Admin (Backoffice)

**⚠️ Rôle requis:** `admin` dans Keycloak

### Statistiques Dashboard
```http
GET /api/admin/statistics?period=today
GET /api/admin/statistics?period=7days
GET /api/admin/statistics?period=30days
GET /api/admin/statistics?period=custom&customStart=2024-01-01T00:00:00&customEnd=2024-01-31T23:59:59
```

**Réponse:**
```json
{
  "totaux": {
    "previsionsHoraires": 1234,
    "previsionsQuotidiennes": 567,
    "activites": 89,
    "configurationsActives": 5,
    "utilisateursDistincts": 12
  },
  "activitesParType": [
    {"type": "SEMIS", "count": 45},
    {"type": "RECOLTE", "count": 28}
  ],
  "synchronisation": {
    "tauxSucces": 95.2,
    "totalSyncs": 433,
    "syncsReussies": 412,
    "syncsEchouees": 21,
    "echecsRecents": [
      {
        "villeId": "1",
        "villeNom": "Tunis",
        "dateDebut": "2024-01-14T10:00:00",
        "messageErreur": "API timeout"
      }
    ]
  },
  "comparaison": {
    "periodeActuelle": {
      "activites": 45,
      "previsionsHoraires": 234
    },
    "periodePrecedente": {
      "activites": 38,
      "previsionsHoraires": 198
    },
    "tendances": {
      "activitesEvolution": 18.4,
      "previsionsHorairesEvolution": 18.2
    }
  },
  "dateMiseAJour": "2024-01-14T14:40:00"
}
```

### Gestion Activités
```http
GET  /api/admin/activities                     # Liste paginée
  ?page=0&size=20
  &villeId=1
  &type=SEMIS
  &verdict=RECOMMANDE
  &dateDebut=2024-01-01&dateFin=2024-01-31
  &search=blé
  &sortBy=dateCreation
  &sortDir=desc

GET  /api/admin/activities/{id}                # Détails
POST /api/admin/activities                     # Créer (au nom d'un user)
PUT  /api/admin/activities/{id}                # Modifier
DELETE /api/admin/activities/{id}              # Supprimer
```

### Gestion Prévisions
```http
# Prévisions Horaires
GET  /api/admin/forecasts/horaires?villeId=1
POST /api/admin/forecasts/horaires             # Créer manuellement
PUT  /api/admin/forecasts/horaires/{id}        # Corriger
DELETE /api/admin/forecasts/horaires/{id}      # Supprimer

# Prévisions Quotidiennes  
GET  /api/admin/forecasts/quotidiennes?villeId=1
POST /api/admin/forecasts/quotidiennes
PUT  /api/admin/forecasts/quotidiennes/{id}
DELETE /api/admin/forecasts/quotidiennes/{id}

DELETE /api/admin/forecasts/villes/{villeId}   # Purger toutes prévisions d'une ville
```

### Synchronisation
```http
GET  /api/admin/sync-configs                   # Liste configs sync
POST /api/admin/sync-configs                   # Créer config
PUT  /api/admin/sync-configs/{id}              # Modifier
DELETE /api/admin/sync-configs/{id}            # Supprimer
POST /api/admin/sync/{villeId}                 # Forcer sync d'une ville
POST /api/admin/sync-all                       # Synchroniser toutes les villes
```

**Créer une config de synchronisation:**
```json
POST /api/admin/sync-configs
{
  "villeId": "1",
  "heuresSynchronisation": ["06:00", "12:00", "18:00"],
  "active": true
}
```

---

## 🔐 Authentification & Sécurité

### Obtenir un Token Keycloak

**1. Via Frontend (Recommandé):**
Le frontend gère automatiquement les tokens via `keycloak-js`.

**2. Via Direct Grant (Tests/Postman):**
```bash
curl -X POST http://localhost:8080/realms/SkyCast/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=skycast-backend" \
  -d "username=admin" \
  -d "password=admin123"
```

**Réponse:**
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "expires_in": 300,
  "refresh_token": "...",
  "token_type": "Bearer"
}
```

### Utiliser le Token
```bash
curl -H "Authorization: Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..." \
     http://localhost:8033/api/activities/mes
```

### Règles de Sécurité

| Endpoint | Rôle Requis | Note |
|----------|-------------|------|
| `/api/forecasts/**` | `user` ou `admin` | Lecture prévisions |
| `/api/activities/mes` | `user` ou `admin` | Mes activités |
| `/api/activities` (POST/PUT/DELETE) | `user` ou `admin` | Mes activités seulement |
| `/api/admin/**` | `admin` | Backoffice admin uniquement |

**⚠️ Important:**
- Les endpoints `/api/admin/**` retournent **403 Forbidden** si le token n'a pas le rôle `admin`
- Les endpoints `/api/activities/**` filtrent automatiquement par `utilisateurId` du token (un user ne voit que SES activités)
- Les admins peuvent voir/modifier/supprimer toutes les activités via `/api/admin/activities/**`

---

## 📨 Événements RabbitMQ

### MS3 Publie

**Exchange:** `skycast.events`  
**Routing Key:** `previsions.actualisees`

**Quand?**
- Après chaque synchronisation réussie de prévisions
- Quand un admin crée/modifie une prévision manuellement

**Message:**
```json
{
  "eventType": "PREVISIONS_ACTUALISEES",
  "villeId": "1",
  "source": "OPEN_METEO",
  "timestamp": "2024-01-14T15:00:00",
  "previsionsQuotidiennes": 7,
  "previsionsHoraires": 168
}
```

**Qui devrait écouter?**
- MS9 (notification-alert-service) - Envoyer alertes aux utilisateurs
- MS7 (weather-history-analytics-service) - Archiver historique
- Votre microservice - Si vous avez besoin de réagir aux nouvelles prévisions

### MS3 Consomme

**Queue:** `ms3.location-deleted.queue`  
**Routing Key:** `location.deleted` (depuis MS1)

**Quand?**
- MS1 publie cet événement quand une ville est supprimée

**Action MS3:**
- Supprime toutes les prévisions de cette ville
- Supprime toutes les activités liées
- Désactive les configs de synchronisation

**Message attendu:**
```json
{
  "villeId": "5",
  "timestamp": "2024-01-14T15:05:00"
}
```

---

## 🔗 Dépendances Externes

### MS1 (location-service) - **REQUIS**
MS3 vérifie l'existence des villes via OpenFeign:
```java
@FeignClient(name = "ms1", url = "${ms1.base-url:http://localhost:8081}")
GET /cities/{villeId}
```

**Configuration:**
```properties
# application.properties
ms1.verification.enabled=true
```

**⚠️ Si MS1 est DOWN:**
- Les endpoints continuent de fonctionner
- Mais création d'activités avec `villeId` invalide retournera **400 Bad Request**

### OpenMeteo API - **REQUIS pour Synchronisation**
```
https://api.open-meteo.com/v1/forecast
  ?latitude=36.8065
  &longitude=10.1815
  &hourly=temperature_2m,precipitation,windspeed_10m,relativehumidity_2m
  &daily=temperature_2m_max,temperature_2m_min,precipitation_sum
  &timezone=auto
```

**Pas de clé API requise** - Service gratuit

### MS2 (irrigation-service) - Optionnel
MS3 ne consomme PAS MS2 directement, mais MS2 consomme MS3:
- MS2 récupère les prévisions via `/api/forecasts/quotidiennes/{villeId}`
- MS2 calcule les besoins en eau basés sur les prévisions

---

## ⚙️ Configuration Avancée

### Variables d'Environnement

```bash
# Serveur
SERVER_PORT=8033

# MongoDB
MONGODB_URI=mongodb://localhost:27017/forecast_db

# Keycloak
KEYCLOAK_ISSUER_URI=http://localhost:8080/realms/SkyCast
KEYCLOAK_JWK_SET_URI=http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs

# Eureka
EUREKA_URL=http://localhost:8761/eureka

# RabbitMQ
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest

# Instance Role
INSTANCE_ROLE=both  # both | producer | consumer

# MS1 Verification
MS1_VERIFICATION_ENABLED=true

# Demo Data
DEMO_DATA_ENABLED=true  # Crée des données de démo si DB vide
```

### Profils Spring

**Défaut (dev):**
```bash
mvn spring-boot:run
```

**Production:**
```bash
mvn spring-boot:run -Dspring.profiles.active=prod
```

---

## 📊 Monitoring & Health Checks

### Health Check
```bash
curl http://localhost:8033/actuator/health
```

**Réponse:**
```json
{
  "status": "UP",
  "components": {
    "mongo": {"status": "UP"},
    "diskSpace": {"status": "UP"},
    "ping": {"status": "UP"}
  }
}
```

**Note:** RabbitMQ est exclu des health checks (`management.health.rabbit.enabled=false`) pour ne pas marquer le service DOWN si RabbitMQ est offline.

### Metrics
```bash
curl http://localhost:8033/actuator/metrics
curl http://localhost:8033/actuator/metrics/http.server.requests
```

### Info
```bash
curl http://localhost:8033/actuator/info
```

**Réponse:**
```json
{
  "app": {
    "name": "forecast-service",
    "version": "1.0.0",
    "description": "MS3 - Weather Forecast Service (SkyCast)",
    "port": "8033"
  }
}
```

---

## 📚 Documentation API Complète

### Swagger UI
Une fois MS3 démarré:
```
http://localhost:8033/swagger-ui.html
```

### OpenAPI JSON
```
http://localhost:8033/v3/api-docs
```

Importez ce JSON dans **Postman** pour avoir toutes les requêtes prêtes à l'emploi.

---

## 🧪 Tests Rapides

### 1. Service UP?
```bash
curl http://localhost:8033/actuator/health
# Attendu: {"status":"UP"}
```

### 2. Authentification OK?
```bash
# Obtenez un token (remplacez username/password)
TOKEN=$(curl -s -X POST http://localhost:8080/realms/SkyCast/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=skycast-backend" \
  -d "username=testuser" \
  -d "password=testpass" | jq -r '.access_token')

# Test endpoint protégé
curl -H "Authorization: Bearer $TOKEN" \
     http://localhost:8033/api/activities/mes
# Attendu: Liste activités (peut être vide [])
```

### 3. MongoDB Connectée?
```bash
curl -H "Authorization: Bearer $TOKEN" \
     http://localhost:8033/api/forecasts/quotidiennes/1
# Attendu: Liste prévisions (peut être vide si pas encore synchronisé)
```

### 4. Eureka Registration OK?
```bash
curl http://localhost:8761/eureka/apps/FORECAST-SERVICE
# Attendu: XML avec instanceId et status UP
```

### 5. Admin Endpoints OK?
```bash
# Token admin requis
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/realms/SkyCast/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=skycast-backend" \
  -d "username=admin" \
  -d "password=admin123" | jq -r '.access_token')

curl -H "Authorization: Bearer $ADMIN_TOKEN" \
     http://localhost:8033/api/admin/statistics?period=today
# Attendu: JSON avec totaux et statistiques
```

---

## 🚨 Troubleshooting

### Erreur: "Failed to connect to MongoDB"
```
Cause: MongoDB n'est pas démarré
Solution:
  - Windows: Démarrer MongoDB service
  - Docker: docker start mongodb
  - Vérifier: mongo --eval "db.stats()"
```

### Erreur: "401 Unauthorized"
```
Cause: Token manquant ou invalide
Solution:
  - Vérifier que vous envoyez "Authorization: Bearer {token}"
  - Vérifier que le token n'est pas expiré (expires_in: 300s = 5min)
  - Obtenir un nouveau token depuis Keycloak
```

### Erreur: "403 Forbidden" sur /api/admin/**
```
Cause: Token n'a pas le rôle "admin"
Solution:
  - Aller dans Keycloak admin console
  - Users → votre user → Role Mappings
  - Ajouter le rôle "admin" depuis Available Roles
  - Obtenir un nouveau token
```

### Erreur: "Ville introuvable" lors création activité
```
Cause: villeId n'existe pas dans MS1
Solution:
  - Vérifier que MS1 est démarré (port 8081)
  - Vérifier que la ville existe: curl http://localhost:8081/cities/{villeId}
  - Ou désactiver la vérification: ms1.verification.enabled=false
```

### Erreur: RabbitMQ connection failed
```
Cause: RabbitMQ n'est pas démarré
Solution:
  - Option 1: Démarrer RabbitMQ (docker start rabbitmq)
  - Option 2: Désactiver RabbitMQ: rabbitmq.enabled=false
Note: Le service reste UP même si RabbitMQ est down
```

### Erreur: "Failed to register with Eureka"
```
Cause: Eureka server n'est pas démarré
Solution:
  - Démarrer Eureka (port 8761)
  - Ou désactiver: eureka.client.register-with-eureka=false
Note: MS3 fonctionne sans Eureka, mais pas de load balancing
```

---

## 📞 Support & Contact

**Responsable MS3:** Votre équipe  
**Code source:** `Backend/forecast-service/`  
**Issues:** Créez une issue dans le repo Git

**Canaux de communication:**
- Slack: #ms3-forecast-service
- Email: dev-ms3@skycast.com
- Daily standup: 9h00

---

## 📝 Changelog

### Version 1.0.0 (Janvier 2024)
- ✅ CRUD prévisions horaires et quotidiennes
- ✅ CRUD activités planifiées avec verdicts intelligents
- ✅ Synchronisation automatique OpenMeteo
- ✅ Endpoints admin backoffice avec statistiques temps réel
- ✅ Pagination, filtres, recherche
- ✅ Authentification Keycloak (rôles user/admin)
- ✅ Événements RabbitMQ (publication + consommation)
- ✅ Vérification existence villes via MS1
- ✅ Health checks et monitoring Actuator
- ✅ Documentation Swagger complète

### À Venir (v1.1.0)
- ⏳ Cache Redis pour prévisions
- ⏳ Historique synchronisation détaillé
- ⏳ Export CSV des activités
- ⏳ Webhooks pour notifications externes
- ⏳ GraphQL endpoints en complément du REST

---

## 🎓 Exemples d'Intégration

### Frontend Angular

**Service:**
```typescript
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class ForecastApiService {
  private baseUrl = 'http://localhost:8085/api/forecasts';
  
  constructor(private http: HttpClient) {}
  
  getPrevisions(villeId: string): Observable<PrevisionQuotidienne[]> {
    return this.http.get<PrevisionQuotidienne[]>(
      `${this.baseUrl}/quotidiennes/${villeId}`
    );
  }
  
  createActivite(request: CreateActiviteRequest): Observable<Activite> {
    return this.http.post<Activite>('/api/activities', request);
  }
}
```

### Autre Microservice Java/Spring

**Client Feign:**
```java
@FeignClient(name = "forecast-service")
public interface ForecastClient {
    
    @GetMapping("/api/forecasts/quotidiennes/{villeId}")
    List<PrevisionQuotidienneResponse> getPrevisions(@PathVariable String villeId);
    
    @GetMapping("/api/forecasts/actuelle/{villeId}")
    MeteoActuelleResponse getMeteoActuelle(@PathVariable String villeId);
    
    @PostMapping("/api/activities")
    ActiviteResponse createActivite(@RequestBody CreateActiviteRequest request);
}
```

### Python Script

```python
import requests

BASE_URL = "http://localhost:8033"
TOKEN = "your_jwt_token_here"

headers = {
    "Authorization": f"Bearer {TOKEN}",
    "Content-Type": "application/json"
}

# Récupérer prévisions
response = requests.get(
    f"{BASE_URL}/api/forecasts/quotidiennes/1",
    headers=headers
)
previsions = response.json()

# Créer activité
activite = {
    "villeId": "1",
    "typeActivite": "SEMIS",
    "dateActivite": "2024-01-20",
    "titre": "Semis blé"
}
response = requests.post(
    f"{BASE_URL}/api/activities",
    headers=headers,
    json=activite
)
result = response.json()
print(f"Verdict: {result['verdict']}")
```

---

**Dernière mise à jour:** 26 Décembre 2026  
**Document version:** 1.0  
**Prêt pour production:** ✅ Oui
