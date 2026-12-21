# 🎯 Comment Voir Mon Application SkyCast

## 📱 Accéder à l'Interface Frontend

### Option 1: Ouvrir dans le Navigateur
```
http://localhost:4200
```

**Ce que vous verrez:**
- Interface utilisateur SkyCast complète
- Prévisions météo pour différentes villes
- Toutes les fonctionnalités de navigation

### Option 2: Vérifier que le Frontend est bien servi
```bash
curl http://localhost:4200
```
Vous devriez voir le HTML de votre application Angular avec `<title>SkyCast</title>`

---

## 🔧 Tester les APIs Backend

### 1. Prévisions Horaires (via Gateway)
```bash
curl http://localhost:8085/api/forecasts/horaires/ville-tunis
```

**Résultat Attendu:** JSON avec 24 prévisions horaires
```json
[
  {
    "id": "...",
    "villeId": "ville-tunis",
    "dateHeure": "2026-12-21T16:00:00",
    "temperature": 24.0,
    "probabilitePluie": 5,
    "condition": "ENSOLEILLE",
    "source": "OPEN_METEO"
  },
  ...
]
```

### 2. Prévisions Quotidiennes (via Gateway)
```bash
curl http://localhost:8085/api/forecasts/quotidiennes/ville-tunis
```

**Résultat Attendu:** JSON avec 7 jours de prévisions

### 3. Vérifier la Santé du Service
```bash
curl http://localhost:8033/actuator/health
```

**Résultat Attendu:**
```json
{
  "status": "UP",
  "components": {
    "mongo": {"status": "UP"},
    "discoveryComposite": {"status": "UP"}
  }
}
```

### 4. Accéder à Swagger UI
```
http://localhost:8033/swagger-ui.html
```

**Ce que vous verrez:** Documentation interactive de toutes vos APIs

---

## 🌐 Vérifier les Services d'Infrastructure

### Eureka Dashboard
```
http://localhost:8761
```
**Ce que vous verrez:** Les services enregistrés (FORECAST-SERVICE, GATEWAY)

### Keycloak Admin Console
```
http://localhost:8080
```
**Credentials:** admin / admin

---

## 🧪 Tests Complets avec PowerShell

### Test 1: Frontend Fonctionne
```powershell
Invoke-WebRequest http://localhost:4200 -UseBasicParsing | Select-Object -ExpandProperty Content
```
✅ Doit afficher le HTML avec "SkyCast"

### Test 2: Backend via Gateway
```powershell
Invoke-WebRequest "http://localhost:8085/api/forecasts/horaires/ville-tunis" -UseBasicParsing | 
  ConvertFrom-Json | 
  Select-Object -First 2
```
✅ Doit afficher les 2 premières prévisions

### Test 3: Backend Direct
```powershell
Invoke-WebRequest "http://localhost:8033/api/forecasts/horaires/ville-tunis" -UseBasicParsing | 
  ConvertFrom-Json | 
  Measure-Object
```
✅ Doit afficher Count: 24

---

## 📊 Voir les Logs en Temps Réel

### Logs du Frontend
```bash
docker-compose logs -f frontend
```

### Logs du Forecast Service
```bash
docker-compose logs -f forecast-service
```

### Logs du Gateway
```bash
docker-compose logs -f gateway
```

### Tous les Logs
```bash
docker-compose logs -f
```

---

## 🎨 Naviguer dans l'Interface Frontend

Une fois sur **http://localhost:4200**, vous devriez voir:

1. **Page d'Accueil:** Dashboard avec les prévisions
2. **Navigation:** Menu pour accéder aux différentes sections
3. **Prévisions Horaires:** Affichage des prévisions heure par heure
4. **Prévisions Quotidiennes:** Affichage des prévisions sur 7 jours
5. **Activités:** (Nécessite authentification)

---

## 🔍 Vérifier que Tout Fonctionne

### Checklist Rapide:

```bash
# 1. Services Docker actifs?
docker-compose ps

# 2. Frontend accessible?
curl http://localhost:4200 -I

# 3. Gateway actif?
curl http://localhost:8085/actuator/health

# 4. Forecast service actif?
curl http://localhost:8033/actuator/health

# 5. Eureka voit les services?
curl http://localhost:8761/eureka/apps

# 6. API retourne des données?
curl http://localhost:8085/api/forecasts/horaires/ville-tunis
```

Tous ces commandes doivent retourner des réponses HTTP 200 ✅

---

## 🚀 Commandes Utiles

### Redémarrer un Service
```bash
docker-compose restart frontend
docker-compose restart forecast-service
docker-compose restart gateway
```

### Rebuild et Redémarrer
```bash
docker-compose up -d --build frontend
docker-compose up -d --build forecast-service
```

### Voir l'état des Conteneurs
```bash
docker-compose ps
```

### Arrêter Tout
```bash
docker-compose down
```

### Démarrer Tout
```bash
docker-compose up -d
```

---

## 🎯 Villes Disponibles pour les Tests

Vos APIs acceptent ces villeId:
- `ville-tunis`
- `ville-sfax`
- `ville-sousse`

**Exemple:**
```bash
curl http://localhost:8085/api/forecasts/horaires/ville-tunis
curl http://localhost:8085/api/forecasts/horaires/ville-sfax
curl http://localhost:8085/api/forecasts/quotidiennes/ville-sousse
```

---

## 💡 En Cas de Problème

### Le Frontend montre une page blanche?
```bash
# Vérifier les logs
docker-compose logs frontend --tail=50

# Rebuild le frontend
docker-compose up -d --build frontend
```

### Les APIs retournent 503 Service Unavailable?
```bash
# Vérifier que Eureka voit les services
curl http://localhost:8761/eureka/apps

# Attendre 30 secondes que les services s'enregistrent
# Puis réessayer
```

### Les APIs retournent 500 Internal Server Error?
```bash
# Vérifier les logs du service
docker-compose logs forecast-service --tail=100

# Vérifier que MongoDB est accessible
docker-compose logs forecast-service | findstr MongoDB
```

---

## 🎉 C'est Tout!

Votre application fonctionne à **100%** !

**Les 3 URLs Principales:**
1. 🌐 Frontend: http://localhost:4200
2. 🚪 Gateway: http://localhost:8085
3. 📊 Eureka: http://localhost:8761

Ouvrez simplement **http://localhost:4200** dans votre navigateur pour voir votre travail! 🚀
