# 🚀 SkyCast - Quick Start

## 📋 Prérequis

1. **Java 17+**
2. **Maven 3.8+**
3. **Node.js 18+** et npm
4. **MongoDB 6+** (port 27017)
5. **PostgreSQL 14+** (port 5432) 
6. **Keycloak 23+** (port 8080)
7. **RabbitMQ 3.12+** (port 5672) - Optionnel

## ⚡ Démarrage Rapide (3 minutes)

### 1. Cloner et Installer

```bash
git clone <votre-repo>
cd skycast-weather-platform
```

### 2. Démarrer les Services Infrastructure

#### MongoDB
```bash
# Windows
net start MongoDB

# Ou Docker
docker run -d -p 27017:27017 --name mongodb mongo:latest
```

#### PostgreSQL
```bash
# Windows: Démarrer depuis Services Windows
# Ou Docker
docker run -d -p 5432:5432 --name postgres \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=skycast_location \
  postgres:14
```

#### Keycloak
```bash
# Docker (recommandé)
docker run -d -p 8080:8080 --name keycloak \
  -e KEYCLOAK_ADMIN=admin \
  -e KEYCLOAK_ADMIN_PASSWORD=admin \
  quay.io/keycloak/keycloak:latest start-dev
```

**Configuration Keycloak (1 fois seulement):**
1. Ouvrir http://localhost:8080
2. Login: `admin` / `admin`
3. Créer realm `SkyCast`
4. Créer client `skycast-backend` et `skycast-frontend`
5. Créer rôles `user` et `admin`
6. Créer un utilisateur et lui assigner un rôle

### 3. Démarrer les Microservices Backend

#### Eureka (Service Discovery)
```bash
cd Backend/eureka
mvn spring-boot:run
```
✓ Accessible sur http://localhost:8761

#### MS1 - Location Service
```bash
cd Backend/location-service
mvn spring-boot:run
```
✓ Port 8081

#### MS3 - Forecast Service
```bash
cd Backend/forecast-service
mvn spring-boot:run
```
✓ Port 8033

**🎉 IMPORTANT:** MS3 s'initialise **automatiquement** au démarrage:
- Crée les configurations de synchronisation pour 5 villes principales
- **Synchronise automatiquement** les prévisions depuis OpenMeteo
- Après 10-30 secondes, vous avez des **données réelles** prêtes à l'emploi

Logs attendus:
```
╔════════════════════════════════════════════════════════════╗
║            MS3 AUTOMATIC INITIALIZATION                    ║
╚════════════════════════════════════════════════════════════╝
→ Creating sync configurations for 5 main cities...
  ✓ Sync config created for city 1
  ...
→ Launching initial synchronization for all cities...
  → Synchronizing city 1...
    ✓ City 1 synchronized successfully
  ...
╔════════════════════════════════════════════════════════════╗
║           INITIALIZATION COMPLETE                          ║
╠════════════════════════════════════════════════════════════╣
║  Sync configs created: 5                                   ║
║  Cities synchronized:  5 success, 0 failed                 ║
║  Forecasts imported:   840 hourly, 35 daily                ║
╠════════════════════════════════════════════════════════════╣
║  ✓ MS3 is READY! Forecasts available immediately          ║
╚════════════════════════════════════════════════════════════╝
```

#### Autres Microservices (Optionnels)
```bash
# MS2 - Irrigation
cd Backend/irrigation-service
mvn spring-boot:run  # Port 8082

# MS4 - Favorites & Preferences
cd Backend/favorites-preferences-service
mvn spring-boot:run  # Port 8084

# MS5 - Air Quality & UV
cd Backend/air-quality-uv-service
mvn spring-boot:run  # Port 8086

# API Gateway
cd Backend/api-gateway
mvn spring-boot:run  # Port 8085
```

### 4. Démarrer le Frontend

```bash
cd Frontend
npm install
npm start
```
✓ Ouvrir http://localhost:4200

## ✅ Vérification

### Backend MS3 fonctionne?
```bash
# Health check
curl http://localhost:8033/actuator/health
# → {"status":"UP"}

# Prévisions disponibles?
curl http://localhost:8033/api/forecasts/quotidiennes/1
# → Devrait retourner un tableau de prévisions
```

### Frontend fonctionne?
1. Ouvrir http://localhost:4200
2. Cliquer "Se connecter"
3. Login Keycloak
4. **Vérifier:** Prévisions météo s'affichent (pas de message "indisponible")

## 🔧 Désactiver l'Auto-Init (si besoin)

Si vous ne voulez PAS que MS3 synchronise automatiquement au démarrage:

**Backend/forecast-service/src/main/resources/application.properties:**
```properties
# Désactiver auto-sync mais garder les configs
app.demo-data.auto-sync=false

# OU désactiver complètement
app.demo-data.enabled=false
```

## 🐛 Problèmes Courants

### "Forecasts indisponibles" sur le frontend

**Cause:** MS3 n'a pas synchronisé les données

**Solution:**
1. Vérifier logs MS3 au démarrage - doit afficher "INITIALIZATION COMPLETE"
2. Si échec sync, vérifier:
   - OpenMeteo API accessible: `curl https://api.open-meteo.com/v1/forecast?latitude=36.8&longitude=10.18&hourly=temperature_2m`
   - MS1 running: `curl http://localhost:8081/actuator/health`
3. Synchronisation manuelle:
   ```bash
   # Avec token admin
   curl -X POST http://localhost:8033/api/admin/sync/1 \
     -H "Authorization: Bearer YOUR_ADMIN_TOKEN"
   ```

### MongoDB connection failed

```bash
# Vérifier MongoDB running
mongo --eval "db.stats()"

# Si erreur, démarrer MongoDB
net start MongoDB  # Windows
# ou
docker start mongodb
```

### Port déjà utilisé

```bash
# Trouver processus qui utilise le port
netstat -ano | findstr :8033

# Tuer le processus
taskkill /PID <PID> /F
```

### Keycloak 401 Unauthorized

1. Vérifier realm `SkyCast` existe
2. Vérifier client `skycast-backend` configuré
3. Obtenir nouveau token (tokens expirent après 5 min)

## 📚 Documentation Complète

- **MS3 (Forecast Service):** `MS3_INTEGRATION_GUIDE.md`
- **Installation complète:** `COMMENT_VOIR_MON_APP.md`

## 🎯 Workflow Développement

```bash
# 1. Pull dernières modifications
git pull

# 2. Redémarrer MS3 (si modifs backend)
cd Backend/forecast-service
mvn spring-boot:run

# 3. Redémarrer Frontend (si modifs frontend)
cd Frontend
npm start

# 4. Tester dans navigateur
# http://localhost:4200
```

## 💡 Astuces Pro

### Vider la DB MongoDB (réinitialiser)
```bash
mongo forecast_db
> db.dropDatabase()
# Redémarrer MS3 → auto-init relance
```

### Voir les données MongoDB
```bash
mongo forecast_db
> db.previsions_quotidiennes.find().limit(5)
> db.configurations_synchronisation.find()
```

### Forcer une synchronisation
```bash
# Via backoffice admin
http://localhost:4200/administration/dashboard
→ Bouton "Synchroniser toutes les villes"

# Via API
POST http://localhost:8033/api/admin/sync-all
Header: Authorization: Bearer {admin_token}
```

---

**✨ C'est tout!** Avec l'auto-initialization, vous avez des données météo **IMMÉDIATEMENT** après le démarrage de MS3. Plus besoin de configuration manuelle! 🎉
