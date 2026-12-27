# Guide complet : Lancer tous les services SkyCast

## Prérequis installés ✅
- Java 17 (ou supérieur)
- Node.js 22+
- PostgreSQL (base `skycast_location` créée)
- MongoDB
- RabbitMQ

## ÉTAPE 1 : Vérifier que les bases de données tournent

```powershell
# Vérifier MongoDB
mongosh --eval "db.version()"

# Vérifier PostgreSQL
# Via pgAdmin ou SQL Shell - la base skycast_location doit exister

# Vérifier RabbitMQ
# UI : http://localhost:15672 (guest/guest)
```

## ÉTAPE 2 : Lancer les services dans IntelliJ (dans cet ordre)

### 1. Eureka (port 8761)
- Ouvrir `Backend/eureka` dans IntelliJ
- Run `EurekaApplication.java`
- Vérifier : http://localhost:8761 (tu dois voir l'interface Eureka)

### 2. MS1 - Location Service (port 8081)
- Ouvrir `Backend/location-service` dans IntelliJ
- **IMPORTANT : Configurer les variables d'environnement**
  - Clic droit sur `Ms1Application.java` → Modify Run Configuration
  - Environment variables → Ajoute :
    ```
    DB_URL=jdbc:postgresql://localhost:5432/skycast_location;DB_USERNAME=postgres;DB_PASSWORD=TON_MOT_DE_PASSE
    ```
  - Remplace `TON_MOT_DE_PASSE` par ton vrai mot de passe PostgreSQL
- Run `Ms1Application.java`
- Vérifier : http://localhost:8081/actuator/health → `{"status":"UP"}`
- Flyway créera automatiquement les tables et les données seed

### 3. MS3 - Forecast Service (port 8033)
- Ouvrir `Backend/forecast-service` dans IntelliJ
- Run `ForecastServiceApplication.java`
- Vérifier : http://localhost:8033/actuator/health

### 4. MS2 - Irrigation Service (port 9082)
- Ouvrir `Backend/irrigation-service` dans IntelliJ
- Run `IrrigationServiceApplication.java`
- Vérifier : http://localhost:9082/actuator/health

### 5. MS4 - Favorites Service (port 8084)
- Ouvrir `Backend/favorites-preferences-service` dans IntelliJ
- Run `FavoritesPreferencesServiceApplication.java`
- Vérifier : http://localhost:8084/actuator/health

### 6. Gateway (port 8085)
- Ouvrir `Backend/Getway/Getway` dans IntelliJ
- Run `GetwayApplication.java`
- Vérifier : http://localhost:8085/actuator/health

## ÉTAPE 3 : Vérifier Eureka

Va sur http://localhost:8761

Tu dois voir tous les services enregistrés :
- MS1
- FORECAST-SERVICE
- IRRIGATION-SERVICE
- FAVORITES-PREFERENCES-SERVICE
- GATEWAY

## ÉTAPE 4 : Lancer le Frontend

```powershell
cd Frontend
npm install
npm start
```

Frontend accessible sur : http://localhost:4200

## ÉTAPE 5 : Tester via le Gateway

```powershell
# Villes
curl http://localhost:8085/api/locations/cities

# Prévisions
curl http://localhost:8085/api/forecasts/horaires/1

# Irrigation
curl http://localhost:8085/api/irrigation/cultures
```

## Mode Visiteur (sans Keycloak)

Dans `Frontend/src/app/core/config/api-config.ts`, vérifie que :
```typescript
export const AUTH_MODE: 'demo' | 'keycloak' = 'demo';
```

## Ports utilisés

| Service | Port |
|---------|------|
| Eureka | 8761 |
| MS1 (Location) | 8081 |
| MS2 (Irrigation) | 9082 |
| MS3 (Forecast) | 8033 |
| MS4 (Favorites) | 8084 |
| Gateway | 8085 |
| Frontend | 4200 |
| PostgreSQL | 5432 |
| MongoDB | 27017 |
| RabbitMQ | 5672 |
| RabbitMQ UI | 15672 |

## Ordre de démarrage résumé

1. **Infrastructure** : PostgreSQL, MongoDB, RabbitMQ (déjà démarrés)
2. **Eureka** (service discovery)
3. **MS1, MS2, MS3, MS4** (microservices - ordre flexible)
4. **Gateway** (après les microservices)
5. **Frontend** (en dernier)

## Troubleshooting

### Eureka ne démarre pas sur 8761
```powershell
# Trouver le processus qui utilise le port
Get-NetTCPConnection -LocalPort 8761 | Select-Object -ExpandProperty OwningProcess
# Tuer le processus (remplace XXXX par le PID)
Stop-Process -Id XXXX -Force
```

### MS1 ne se connecte pas à PostgreSQL
- Vérifie que la base `skycast_location` existe
- Vérifie le mot de passe dans les variables d'environnement
- Vérifie que PostgreSQL écoute sur `localhost:5432`

### Les services ne s'enregistrent pas dans Eureka
- Attends 30 secondes (délai de heartbeat)
- Rafraîchis http://localhost:8761
- Vérifie que Eureka est bien démarré avant les autres services
