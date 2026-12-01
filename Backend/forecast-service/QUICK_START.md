# Quick Start - RabbitMQ Atelier

## ⚠️ Si Port Déjà Utilisé

Vérifier et arrêter les instances existantes :
```powershell
# Trouver les processus
netstat -ano | findstr :8083
netstat -ano | findstr :8084

# Arrêter le processus (remplacer <PID> par le numéro)
taskkill /F /PID <PID>
```

## Commandes Rapides

### PowerShell (Recommandé)

#### 1. Démarrer Eureka (Terminal 1)
```powershell
cd Backend\eureka
mvn spring-boot:run
```

#### 2. Démarrer Consumer Instance (Terminal 2)
```powershell
cd Backend\forecast-service
mvn spring-boot:run `"-Dserver.port=8084`" `"-Dinstance.role=consumer`"
```

#### 3. Démarrer Producer Instance (Terminal 3)
```powershell
cd Backend\forecast-service
mvn spring-boot:run `"-Dserver.port=8083`" `"-Dinstance.role=producer`"
```

### CMD (Alternative)

#### 2. Consumer Instance
```cmd
cd Backend\forecast-service
mvn spring-boot:run -Dserver.port=8084 -Dinstance.role=consumer
```

#### 3. Producer Instance
```cmd
cd Backend\forecast-service
mvn spring-boot:run -Dserver.port=8083 -Dinstance.role=producer
```

## 🎯 Solution la Plus Simple: IntelliJ Run Configurations

### Configuration 1: Consumer (8084)
1. Ouvrir Run → Edit Configurations
2. Cliquer sur "+" → Spring Boot
3. Paramètres:
   - **Name**: `Forecast Consumer (8084)`
   - **Main class**: `com.skycast.forecastservice.ForecastServiceApplication`
   - **VM options**: `-Dserver.port=8084 -Dinstance.role=consumer`
   - **Working directory**: `$MODULE_WORKING_DIR$`
4. Cliquer Apply

### Configuration 2: Producer (8083)
1. Dupliquer la configuration Consumer
2. Modifier:
   - **Name**: `Forecast Producer (8083)`
   - **VM options**: `-Dserver.port=8083 -Dinstance.role=producer`
3. Cliquer Apply

### Lancer les Deux Instances
1. Sélectionner "Forecast Consumer (8084)" dans la toolbar
2. Cliquer le bouton Run (▶️)
3. Attendre le démarrage complet
4. Sélectionner "Forecast Producer (8083)"
5. Cliquer Run (▶️) à nouveau

### 4. Tester avec Postman

**POST** `http://localhost:8083/api/admin/previsions/quotidiennes`

Headers:
```
Content-Type: application/json
```

Body:
```json
{
  "villeId": "ville-tunis",
  "date": "2026-12-15",
  "temperatureMin": 15.0,
  "temperatureMax": 25.0,
  "condition": "ENSOLEILLE"
}
```

### 5. Vérifier les Résultats

**Console Producer (8083)** :
```
Notification envoyée à RabbitMQ : Nouvelle prévision quotidienne disponible : ville-tunis le 2026-12-15 (15.0°C - 25.0°C)
```

**Console Consumer (8084)** :
```
===========================
 NOUVELLE NOTIFICATION 
===========================
Nouvelle prévision quotidienne disponible : ville-tunis le 2026-12-15 (15.0°C - 25.0°C)
===========================
```

**RabbitMQ Interface** : http://localhost:15672 (guest/guest)
- Queue `forecastQueue` existe
- 1 consumer connecté

## Test Asynchrone

1. Arrêter consumer (Ctrl+C dans terminal 2)
2. Créer 2-3 prévisions avec Postman
3. Vérifier RabbitMQ : Messages "Ready" accumulent
4. Redémarrer consumer
5. Observer : Messages consommés immédiatement

## Autres Endpoints

**GET** `http://localhost:8083/api/forecasts/quotidiennes` - Voir toutes les prévisions
**GET** `http://localhost:8083/api/forecasts/quotidiennes/ville/ville-tunis` - Par ville

## Villes Disponibles
- ville-tunis
- ville-paris
- ville-london

## Conditions Météo
- ENSOLEILLE
- NUAGEUX
- PLUIE
- ORAGE
- NEIGE
- BROUILLARD
