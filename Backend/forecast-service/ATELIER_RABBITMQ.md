# Atelier RabbitMQ - Communication Asynchrone entre Instances

## Objectif
Mettre en œuvre une communication asynchrone entre deux instances du microservice forecast-service à l'aide de RabbitMQ.

## Scénario
- **Instance Productrice (port 8083)** : Crée une prévision quotidienne via l'API REST → publie un message dans RabbitMQ
- **Instance Consommatrice (port 8084)** : Reçoit le message et affiche une notification dans sa console

## Prérequis

### 1. Installation de RabbitMQ (Déjà configuré)
✅ RabbitMQ doit être installé et démarré sur votre machine
✅ Interface web accessible : http://localhost:15672 (guest/guest)

### 2. Services requis
- MongoDB (port 27017)
- Eureka Server (port 8761)
- RabbitMQ (port 5672 pour AMQP, 15672 pour l'interface web)

## Configuration Réalisée

### A. Dépendance Spring AMQP
✅ Déjà présente dans `pom.xml` :
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-amqp</artifactId>
</dependency>
```

### B. Configuration RabbitMQ
✅ Configuré dans `application.properties` :
```properties
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest
```

### C. Queue RabbitMQ
✅ Queue `forecastQueue` déclarée dans `RabbitMQConfig.java` :
```java
public static final String FORECAST_QUEUE = "forecastQueue";

@Bean
public Queue forecastQueue() {
    return new Queue(FORECAST_QUEUE, true);  // durable
}
```

### D. Consumer (ForecastConsumer)
✅ Écoute la queue et affiche les notifications :
```java
@RabbitListener(queues = RabbitMQConfig.FORECAST_QUEUE)
public void recevoirNotification(String message) {
    System.out.println("===========================");
    System.out.println(" NOUVELLE NOTIFICATION ");
    System.out.println("===========================");
    System.out.println(message);
    System.out.println("===========================");
}
```

### E. Producer (ForecastProducer)
✅ Publie les messages dans la queue :
```java
public void envoyerNotification(String message) {
    rabbitTemplate.convertAndSend(RabbitMQConfig.FORECAST_QUEUE, message);
    System.out.println("Notification envoyée à RabbitMQ : " + message);
}
```

### F. Intégration dans PrevisionQuotidienneService
✅ La méthode `creerManuelle()` publie un message après sauvegarde :
```java
PrevisionQuotidienne saved = repository.save(doc);

String message = "Nouvelle prévision quotidienne disponible : " 
        + saved.getVilleId() + " le " + saved.getDate() 
        + " (" + saved.getTemperatureMin() + "°C - " + saved.getTemperatureMax() + "°C)";

forecastProducer.envoyerNotification(message);
```

## Test de l'Application

### Étape 1 : Démarrer dans le bon ordre

1. **RabbitMQ** : Vérifier qu'il est démarré
   ```cmd
   rabbitmqctl status
   ```

2. **MongoDB** : Doit être démarré sur port 27017

3. **Eureka Server** (port 8761)
   ```cmd
   cd Backend\eureka
   mvn spring-boot:run
   ```

4. **Instance Consommatrice** (port 8084) - Démarrer EN PREMIER
   ```cmd
   cd Backend\forecast-service
   mvn spring-boot:run -Dserver.port=8084 -Dinstance.role=consumer
   ```
   ⚠️ Démarrer le consumer en premier pour que la queue soit déclarée

5. **Instance Productrice** (port 8083)
   ```cmd
   cd Backend\forecast-service
   mvn spring-boot:run -Dserver.port=8083 -Dinstance.role=producer
   ```

**Alternative avec IntelliJ IDEA:**
- Créer deux Run Configurations avec VM options:
  - Consumer: `-Dserver.port=8084 -Dinstance.role=consumer`
  - Producer: `-Dserver.port=8083 -Dinstance.role=producer`

### Étape 2 : Vérifier RabbitMQ

Ouvrir http://localhost:15672
- Username: `guest`
- Password: `guest`

Dans **Queues and Streams**, vérifier :
- Queue `forecastQueue` existe
- 1 consumer connecté (instance 8084)

### Étape 3 : Créer une Prévision avec Postman

**Méthode** : POST  
**URL** : `http://localhost:8083/api/admin/previsions/quotidiennes`  
**Headers** :
```
Content-Type: application/json
```

**Body** (raw JSON) :
```json
{
  "villeId": "ville-tunis",
  "date": "2026-12-15",
  "temperatureMin": 15.0,
  "temperatureMax": 25.0,
  "condition": "ENSOLEILLE"
}
```

### Étape 4 : Résultats Attendus

#### Console Instance Productrice (8083) :
```
Notification envoyée à RabbitMQ : Nouvelle prévision quotidienne disponible : ville-tunis le 2026-12-15 (15.0°C - 25.0°C)
```

#### Console Instance Consommatrice (8084) :
```
===========================
 NOUVELLE NOTIFICATION 
===========================
Nouvelle prévision quotidienne disponible : ville-tunis le 2026-12-15 (15.0°C - 25.0°C)
===========================
```

#### Interface RabbitMQ :
- Dans **Queues and Streams > forecastQueue** :
  - Messages Ready : 0 (après consommation)
  - Message rate : activité visible lors de la publication

### Étape 5 : Test Communication Asynchrone

#### Test 1 : Arrêter le Consumer
1. Arrêter l'instance consommatrice (port 8084)
2. Créer une nouvelle prévision avec Postman
3. Dans RabbitMQ interface > **forecastQueue** :
   - Vérifier **Ready : 1** (message en attente)
4. Redémarrer l'instance consommatrice (port 8084)
5. Observer :
   - Le message est consommé immédiatement
   - **Ready : 0**
   - Notification affichée dans la console du consumer

#### Test 2 : Créer Plusieurs Prévisions
1. Créer 3-4 prévisions rapidement avec Postman
2. Observer les notifications s'afficher une par une dans le consumer

## Endpoints API disponibles

### Public (Sans JWT)
- `GET /api/forecasts/quotidiennes` - Toutes les prévisions
- `GET /api/forecasts/quotidiennes/ville/{villeId}` - Par ville
- `GET /api/forecasts/quotidiennes/{id}` - Par ID

### Admin (Sans JWT en mode dev)
- `POST /api/admin/previsions/quotidiennes` - Créer une prévision (déclenche RabbitMQ)
- `PUT /api/admin/previsions/quotidiennes/{id}` - Corriger
- `DELETE /api/admin/previsions/quotidiennes/{id}` - Supprimer
- `DELETE /api/admin/previsions/quotidiennes/ville/{villeId}` - Purger par ville

## Villes disponibles (DataInitializer)
- `ville-tunis`
- `ville-paris`
- `ville-london`

## Notes Importantes

1. **Queue Durable** : La queue `forecastQueue` est durable, elle survit au redémarrage de RabbitMQ
2. **Messages Non Persistants** : Les messages texte simples ne sont pas persistants par défaut
3. **Communication Asynchrone** : La publication RabbitMQ n'est pas atomique avec la transaction MongoDB
4. **Load Balancing** : Le gateway utilise Round Robin par défaut pour router vers les instances
5. **Health Check** : RabbitMQ health check est désactivé (`management.health.rabbit.enabled=false`) pour permettre le démarrage sans RabbitMQ

## Différences avec l'Atelier Original

| Aspect | Atelier Original | Notre Implémentation |
|--------|------------------|---------------------|
| Microservices | Job MS (MySQL) ↔ Candidat MS (H2) | Forecast-Service Instance 1 ↔ Instance 2 |
| Base de données | MySQL + H2 | MongoDB (même base) |
| Message | "Nouvelle offre : {jobName}" | "Nouvelle prévision : {ville} le {date}" |
| Entité | Job (offre d'emploi) | PrevisionQuotidienne (météo) |
| Controller | JobController | AdminController (previsions quotidiennes) |
| Service | JobService.create() | PrevisionQuotidienneService.creerManuelle() |
| Configuration | Deux projets séparés | Même projet, profils différents |

## Bilan

✅ Instance productrice crée une prévision et publie un message texte dans RabbitMQ  
✅ Instance consommatrice consomme ce message et affiche une notification  
✅ Aucun appel REST direct entre les deux instances  
✅ Le test avec arrêt/redémarrage du consommateur démontre l'intérêt de la file d'attente
