# Guide de Démarrage Complet - SkyCast Platform

## Prérequis à Vérifier

- [ ] PostgreSQL installé et démarré (port 5432)
- [ ] MongoDB installé et démarré (port 27017)
- [ ] RabbitMQ installé et démarré (ports 5672, 15672)
- [ ] Java 17+ installé
- [ ] Maven installé
- [ ] Node.js 18+ installé
- [ ] Keycloak téléchargé dans `C:\keycloak\keycloak-26.8.4\keycloak-26.8.4\`

---

## ÉTAPE 1: Démarrer les Bases de Données

### 1.1 PostgreSQL (si pas déjà démarré)

**Vérifier si PostgreSQL est démarré:**
```cmd
psql -U postgres -c "SELECT version();"
```

**Si erreur, démarrer le service:**
```cmd
net start postgresql-x64-15
```
*(Remplace "postgresql-x64-15" par le nom de ton service PostgreSQL)*

**Vérifier les bases de données:**
```cmd
psql -U postgres -c "\l"
```

Tu dois voir:
- `keycloak` (pour Keycloak)
- `skycast_location` (pour MS1)

### 1.2 MongoDB

**Vérifier si MongoDB est démarré:**
```cmd
mongosh --eval "db.version()"
```

**Si erreur, démarrer MongoDB:**
- Ouvre "Services" Windows (services.msc)
- Cherche "MongoDB"
- Clique droit → Démarrer

**Vérifier la base MS3:**
```cmd
mongosh
use skycast_forecast
show collections
exit
```

### 1.3 RabbitMQ (optionnel mais recommandé)

**Vérifier RabbitMQ:**
```cmd
curl http://localhost:15672
```

Ou ouvre: http://localhost:15672 dans le navigateur (guest/guest)

**Si pas démarré:**
- Ouvre "Services" Windows
- Cherche "RabbitMQ"
- Clique droit → Démarrer

---

## ÉTAPE 2: Démarrer Keycloak avec PostgreSQL

### 2.1 Ouvrir CMD dans le dossier Keycloak

```cmd
cd C:\keycloak\keycloak-26.8.4\keycloak-26.8.4\
```

### 2.2 Lancer Keycloak avec PostgreSQL

```cmd
set KC_DB=postgres
set KC_DB_URL=jdbc:postgresql://localhost:5432/keycloak
set KC_DB_USERNAME=postgres
set KC_DB_PASSWORD=postgres
set KC_HEALTH_ENABLED=true
set KC_METRICS_ENABLED=true
set KC_HTTP_RELATIVE_PATH=/
set KC_HOSTNAME_STRICT=false
set KC_PROXY=edge

bin\kc.bat start-dev --import-realm
```

**Attendre le message:**
```
Running the server in development mode. DO NOT use this configuration in production.
Listening on: http://0.0.0.0:8080
```

### 2.3 Vérifier Keycloak

Ouvre: http://localhost:8080

- Si tu vois la page Keycloak → ✅ OK
- Login admin: http://localhost:8080/admin
  - Username: `admin@skycast.com`
  - Password: `admin`

**Si tu ne peux pas te connecter:**
1. Vérifie que le fichier `C:\keycloak\keycloak-26.8.4\keycloak-26.8.4\data\import\SkyCast-realm.json` existe
2. Redémarre Keycloak avec `--import-realm`

---

## ÉTAPE 3: Démarrer Eureka (Service Registry)

### 3.1 Ouvrir un NOUVEAU terminal CMD

```cmd
cd C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\eureka
```

### 3.2 Compiler et démarrer

```cmd
mvn clean package -DskipTests
java -jar target\eureka-1.0.0.jar
```

**Attendre le message:**
```
Started EurekaApplication in X seconds
```

### 3.3 Vérifier Eureka

Ouvre: http://localhost:8761

Tu devrais voir le tableau de bord Eureka (vide pour l'instant)

**⚠️ GARDE CE TERMINAL OUVERT**

---

## ÉTAPE 4: Démarrer MS1 (Location Service)

### 4.1 Ouvrir un NOUVEAU terminal CMD

```cmd
cd C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\location-service
```

### 4.2 Compiler et démarrer

```cmd
mvn clean package -DskipTests
java -jar target\location-service-1.0.0.jar
```

**Attendre les messages:**
```
Flyway migration completed
Started LocationServiceApplication in X seconds
Registered with Eureka: location-service
```

### 4.3 Vérifier MS1

**Test API:**
```cmd
curl http://localhost:8081/api/villes
```

Tu devrais voir une liste JSON de villes.

**Vérifier dans Eureka:**
Ouvre http://localhost:8761 → Tu devrais voir "LOCATION-SERVICE" dans la liste

**⚠️ GARDE CE TERMINAL OUVERT**

---

## ÉTAPE 5: Démarrer MS3 (Forecast Service)

### 5.1 Ouvrir un NOUVEAU terminal CMD

```cmd
cd C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\forecast-service
```

### 5.2 Compiler et démarrer

```cmd
mvn clean package -DskipTests
java -jar target\forecast-service-1.0.0.jar
```

**Attendre les messages:**
```
MongoDB connected: skycast_forecast
Started ForecastServiceApplication in X seconds
Registered with Eureka: forecast-service
[DataInitializer] Auto-sync enabled, triggering initial sync...
Imported 288 hourly forecasts and 12 daily forecasts
```

### 5.3 Vérifier MS3

**Test API:**
```cmd
curl http://localhost:8033/api/forecasts/quotidiennes/1
```

Tu devrais voir 7 jours de prévisions JSON.

**Vérifier dans Eureka:**
Ouvre http://localhost:8761 → Tu devrais voir "FORECAST-SERVICE"

**⚠️ GARDE CE TERMINAL OUVERT**

---

## ÉTAPE 6: Démarrer Gateway (API Gateway)

### 6.1 Ouvrir un NOUVEAU terminal CMD

```cmd
cd C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\Getway\Getway
```

### 6.2 Compiler et démarrer

```cmd
mvn clean package -DskipTests
java -jar target\gateway-1.0.0.jar
```

**Attendre le message:**
```
Started GatewayApplication in X seconds
Registered with Eureka: gateway
```

### 6.3 Vérifier Gateway

**Test routing:**
```cmd
curl http://localhost:8085/api/villes
```

Cela devrait router vers MS1 et retourner les villes.

```cmd
curl http://localhost:8085/api/forecasts/quotidiennes/1
```

Cela devrait router vers MS3 et retourner les prévisions.

**⚠️ GARDE CE TERMINAL OUVERT**

---

## ÉTAPE 7: Démarrer le Frontend (Angular)

### 7.1 Ouvrir un NOUVEAU terminal CMD

```cmd
cd C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Frontend
```

### 7.2 Installer les dépendances (si première fois)

```cmd
npm install
```

### 7.3 Démarrer le serveur de développement

```cmd
npm start
```

**Attendre le message:**
```
Application bundle generation complete.
Watch mode enabled. Watching for file changes...
** Angular Live Development Server is listening on localhost:4200
```

### 7.4 Ouvrir l'application

Ouvre: http://localhost:4200

Tu devrais voir la page de connexion SkyCast

**⚠️ GARDE CE TERMINAL OUVERT**

---

## ÉTAPE 8: Tester l'Application Complète

### 8.1 Se connecter comme Admin

1. Ouvre http://localhost:4200
2. Clique sur "Se connecter avec Keycloak"
3. Entre:
   - Username: `admin@skycast.com`
   - Password: `admin`
4. Tu seras redirigé vers `/administration/dashboard`

### 8.2 Se connecter comme Utilisateur Normal

1. Ouvre http://localhost:4200 (en navigation privée ou autre navigateur)
2. Clique sur "Se connecter avec Keycloak"
3. Entre:
   - Username: `test@skycast.com`
   - Password: `test`
4. Tu seras redirigé vers `/` (page d'accueil)

### 8.3 Créer un Nouvel Utilisateur

1. Ouvre http://localhost:4200
2. Va à l'onglet "Inscription"
3. Clique sur "Créer un compte gratuitement"
4. Remplis le formulaire Keycloak
5. Tu seras redirigé vers `/` après inscription

---

## RÉCAPITULATIF: Ordre de Démarrage

```
1. PostgreSQL   ✅ (service Windows)
2. MongoDB      ✅ (service Windows)
3. RabbitMQ     ✅ (service Windows - optionnel)
4. Keycloak     ✅ (port 8080) CMD #1
5. Eureka       ✅ (port 8761) CMD #2
6. MS1          ✅ (port 8081) CMD #3
7. MS3          ✅ (port 8033) CMD #4
8. Gateway      ✅ (port 8085) CMD #5
9. Frontend     ✅ (port 4200) CMD #6
```

---

## Vérification Rapide de Tous les Services

### Script de Test Rapide

Copie et exécute dans CMD:

```cmd
echo === PostgreSQL ===
psql -U postgres -c "SELECT version();"

echo.
echo === MongoDB ===
mongosh --eval "db.version()"

echo.
echo === Keycloak ===
curl -s http://localhost:8080/health/ready

echo.
echo === Eureka ===
curl -s http://localhost:8761/actuator/health

echo.
echo === MS1 ===
curl -s http://localhost:8081/actuator/health

echo.
echo === MS3 ===
curl -s http://localhost:8033/actuator/health

echo.
echo === Gateway ===
curl -s http://localhost:8085/actuator/health

echo.
echo === Frontend ===
curl -s http://localhost:4200
```

---

## Problèmes Courants

### Problème: "Port already in use"

**Solution:**
```cmd
netstat -ano | findstr :8080
taskkill /PID <PID> /F
```

Remplace `8080` par le port bloqué et `<PID>` par le numéro affiché.

### Problème: Keycloak - "Could not connect to database"

**Solution:**
1. Vérifie que PostgreSQL est démarré
2. Vérifie que la base `keycloak` existe:
   ```cmd
   psql -U postgres -c "\l"
   ```
3. Si la base n'existe pas:
   ```cmd
   psql -U postgres -c "CREATE DATABASE keycloak;"
   ```

### Problème: MS3 - "MongoDB connection failed"

**Solution:**
1. Vérifie MongoDB:
   ```cmd
   mongosh --eval "db.version()"
   ```
2. Si erreur, démarre MongoDB dans Services Windows

### Problème: Frontend - "Could not resolve dependency"

**Solution:**
```cmd
cd Frontend
rmdir /s /q node_modules
npm install
```

### Problème: Gateway - "No instances available"

**Solution:**
1. Attends 30 secondes (Eureka registration)
2. Vérifie http://localhost:8761 que MS1 et MS3 sont enregistrés
3. Redémarre Gateway

---

## Arrêter Tous les Services

**Pour arrêter proprement:**

1. Appuie sur `Ctrl+C` dans chaque terminal CMD (Frontend, Gateway, MS3, MS1, Eureka, Keycloak)
2. Arrête les services Windows si nécessaire:
   - PostgreSQL (peut rester actif)
   - MongoDB (peut rester actif)
   - RabbitMQ (peut rester actif)

---

## Accès Rapides

| Service | URL | Credentials |
|---------|-----|-------------|
| **Frontend** | http://localhost:4200 | - |
| **Keycloak Admin** | http://localhost:8080/admin | admin@skycast.com / admin |
| **Eureka Dashboard** | http://localhost:8761 | - |
| **RabbitMQ Console** | http://localhost:15672 | guest / guest |
| **MS1 API Docs** | http://localhost:8081/swagger-ui.html | - |
| **MS3 API Docs** | http://localhost:8033/swagger-ui.html | - |
| **Gateway** | http://localhost:8085/api/* | - |

---

## Comptes de Test

| Email | Password | Rôle | Accès |
|-------|----------|------|-------|
| admin@skycast.com | admin | admin | /administration/dashboard |
| test@skycast.com | test | user | / (accueil) |

---

## Prochaines Étapes

Une fois tout démarré et vérifié:

1. ✅ Teste les endpoints modifiés:
   - GET `/api/forecasts/horaires/1` - Vérifie données futures uniquement
   - GET `/api/admin/activities` - Teste pagination et tri
   - POST `/api/admin/sync-all` - Teste sync résiliente

2. ✅ Continue les fixes restants selon `MS3_FIXES_APPLIED.md`

3. ✅ Crée l'écran admin activities management

Bon courage! 🚀
