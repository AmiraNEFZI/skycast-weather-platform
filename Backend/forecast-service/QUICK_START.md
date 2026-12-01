# Quick Start - RabbitMQ Atelier

## ⚠️ Si Port 8761 Déjà Utilisé

Vérifier et arrêter Eureka existant :
```cmd
netstat -ano | findstr :8761
taskkill /F /PID <numero_PID>
```

## Commandes Rapides (CMD - Windows)

### 1. Démarrer Eureka (Terminal 1)
```cmd
cd Backend\eureka
mvn spring-boot:run
```
Attendre : `Started EurekaApplication` sur http://localhost:8761

### 2. Démarrer Consumer Instance (Terminal 2)
```cmd
cd Backend\forecast-service
mvn spring-boot:run -Dserver.port=8084 -Dinstance.role=consumer
```
Attendre : `Started ForecastServiceApplication` sur port 8084

### 3. Démarrer Producer Instance (Terminal 3)
```cmd
cd Backend\forecast-service
mvn spring-boot:run -Dserver.port=8083 -Dinstance.role=producer
```
Attendre : `Started ForecastServiceApplication` sur port 8083

## Alternative: Utiliser IntelliJ Run Configurations

### Configuration 1: Consumer (8084)
- Main class: `com.skycast.forecastservice.ForecastServiceApplication`
- VM options: `-Dserver.port=8084 -Dinstance.role=consumer`
- Name: `Forecast Consumer (8084)`

### Configuration 2: Producer (8083)
- Main class: `com.skycast.forecastservice.ForecastServiceApplication`
- VM options: `-Dserver.port=8083 -Dinstance.role=producer`
- Name: `Forecast Producer (8083)`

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
