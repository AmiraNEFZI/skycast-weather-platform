# Démarrer MS1 (Location Service) - Guide Rapide

## Prérequis

1. **PostgreSQL** doit être installé et démarré
2. **Base de données** `skycast_location` doit exister
3. **Eureka** doit être démarré sur port 8761

---

## Méthode 1: Via Terminal Windows (CMD)

### Étape 1: Ouvrir un terminal CMD

```cmd
cd C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\location-service
```

### Étape 2: Démarrer le service

```cmd
.\mvnw.cmd spring-boot:run
```

**OU si vous avez Maven installé globalement:**

```cmd
mvn spring-boot:run
```

### Logs attendus:

```
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/
 :: Spring Boot ::               (v3.5.15)

[MS1] Starting application on port 8081...
[MS1] Registered with Eureka
```

---

## Méthode 2: Via IntelliJ (Sans Maven Sidebar)

### Étape 1: Trouver la classe Main

1. Ouvrir IntelliJ IDEA
2. Dans l'explorateur de fichiers (Project), naviguer vers:
   ```
   Backend/location-service/src/main/java/tn/esprit/ms1/Ms1Application.java
   ```
3. Ouvrir le fichier `Ms1Application.java`

### Étape 2: Lancer le service

**Option A: Click droit sur la classe**
1. Click droit sur `Ms1Application.java` dans l'explorateur
2. Sélectionner **"Run 'Ms1Application'"**

**Option B: Icône verte dans l'éditeur**
1. Ouvrir `Ms1Application.java`
2. Chercher la ligne `public class Ms1Application`
3. Cliquer sur l'icône verte ▶️ à gauche du numéro de ligne
4. Sélectionner **"Run 'Ms1Application'"**

### Étape 3: Vérifier que le service démarre

Dans l'onglet **Run** en bas d'IntelliJ, vous devriez voir:
```
[MS1] Started Ms1Application in X seconds
```

---

## Méthode 3: Créer une Configuration Run dans IntelliJ

### Étape 1: Ouvrir Run/Debug Configurations

1. Menu: **Run** → **Edit Configurations...**
2. Cliquer sur **+** (Add New Configuration)
3. Sélectionner **Application**

### Étape 2: Configurer

**Configuration:**
- **Name:** `MS1 - Location Service`
- **Module:** `location-service`
- **Main class:** `tn.esprit.ms1.Ms1Application`
- **VM options:** (laisser vide)
- **Program arguments:** (laisser vide)
- **Working directory:** `$MODULE_WORKING_DIR$`
- **Environment variables:** (optionnel, voir section ci-dessous)
- **Use classpath of module:** `location-service`
- **JRE:** `17` (ou votre version de Java)

### Étape 3: Variables d'environnement (Optionnel)

Si vous voulez utiliser des valeurs personnalisées:

```
DB_URL=jdbc:postgresql://localhost:5432/skycast_location
DB_USERNAME=postgres
DB_PASSWORD=postgres
EUREKA_URL=http://localhost:8761/eureka/
```

### Étape 4: Sauvegarder et Lancer

1. Cliquer **OK**
2. Sélectionner la configuration dans la dropdown en haut à droite
3. Cliquer sur le bouton ▶️ **Run**

---

## Vérifier que MS1 fonctionne

### 1. Vérifier les logs

Dans les logs, chercher:
```
[MS1] Tomcat started on port 8081
[MS1] Registering with Eureka
```

### 2. Vérifier Eureka

Ouvrir: http://localhost:8761

Vous devriez voir `MS1` dans la liste des services avec status **UP**

### 3. Tester l'API

**Get cities:**
```bash
curl http://localhost:8081/cities
```

**Réponse attendue:**
```json
[
  {
    "id": 1,
    "name": "Tunis",
    "countryCode": "TN",
    "latitude": 36.8065,
    "longitude": 10.1815,
    "timezone": "Africa/Tunis"
  },
  {
    "id": 2,
    "name": "Sousse",
    "countryCode": "TN",
    "latitude": 35.8256,
    "longitude": 10.6346,
    "timezone": "Africa/Tunis"
  }
]
```

---

## Problèmes Courants

### Erreur: PostgreSQL connection refused

**Cause:** PostgreSQL n'est pas démarré

**Solution:**
```cmd
# Windows
net start postgresql-x64-16

# OU via Services Windows
# Win + R → services.msc → Chercher PostgreSQL → Démarrer
```

### Erreur: Database "skycast_location" does not exist

**Cause:** La base de données n'existe pas

**Solution:**
```cmd
# Se connecter à PostgreSQL
psql -U postgres

# Créer la base
CREATE DATABASE skycast_location;

# Quitter
\q
```

### Erreur: Port 8081 already in use

**Cause:** Un autre service utilise le port 8081

**Solution:**
```cmd
# Trouver le processus
netstat -ano | findstr :8081

# Tuer le processus (remplacer PID par le numéro trouvé)
taskkill /PID <PID> /F
```

### Erreur: Eureka connection refused

**Cause:** Eureka n'est pas démarré

**Solution:**
```cmd
# Dans un autre terminal
cd Backend\eureka
.\mvnw.cmd spring-boot:run

# OU dans IntelliJ, lancer EurekaApplication.java
```

---

## Ordre de Démarrage Recommandé

Pour que tout fonctionne correctement:

```
1. PostgreSQL    (port 5432)
2. MongoDB       (port 27017)
3. RabbitMQ      (port 5672)
4. Eureka        (port 8761)
5. MS1           (port 8081)
6. MS3           (port 8033)
7. Gateway       (port 8085)
8. Frontend      (port 4200)
```

---

## Commandes Rapides (Résumé)

### Démarrer tout depuis la racine du projet:

**Terminal 1 - Eureka:**
```cmd
cd Backend\eureka
mvnw spring-boot:run
```

**Terminal 2 - MS1:**
```cmd
cd Backend\location-service
mvnw spring-boot:run
```

**Terminal 3 - MS3:**
```cmd
cd Backend\forecast-service
mvnw spring-boot:run
```

**Terminal 4 - Gateway:**
```cmd
cd Backend\Getway\Getway
mvnw spring-boot:run
```

**Terminal 5 - Frontend:**
```cmd
cd Frontend
npm start
```

---

## Vérification Finale

Une fois tous les services démarrés:

1. **Eureka Dashboard:** http://localhost:8761
   - Doit montrer: EUREKA, MS1, FORECAST-SERVICE, GATEWAY

2. **MS1 API:** http://localhost:8081/cities
   - Doit retourner la liste des villes

3. **MS3 via Gateway:** http://localhost:8085/api/forecasts/horaires/1
   - Doit retourner les prévisions horaires pour Tunis

4. **Frontend:** http://localhost:4200
   - L'application Angular doit s'afficher

---

**Si vous avez des erreurs, envoyez-moi les logs et je vous aiderai!**
