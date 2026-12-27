# MS3 (Forecast Service) - Événements RabbitMQ

**Exchange commun:** `skycast.events` (type: topic, durable: true, autoDelete: false)

---

## 🔄 MS3 EST PRODUCTEUR

### Événement: `previsions.actualisees`

**Quand:** Après chaque synchronisation réussie des prévisions météo d'une ville avec OpenMeteo

**Routing Key:** `previsions.actualisees`

**Consommateurs:**
- MS5 (`ms5.previsions-actualisees.queue`) : Pour notifier les utilisateurs ayant cette ville en favori
- MS7 (`ms7.previsions.queue`) : Pour l'historique et l'analytique

**Payload JSON:**
```json
{
  "cityId": 1,
  "villeId": "1",
  "cityName": "Tunis",
  "synchroniseLe": "2026-12-21T10:30:00Z",
  "nombrePrevisionsHoraires": 24,
  "nombrePrevisionsQuotidiennes": 7,
  "occurredAt": "2026-12-21T10:30:00Z"
}
```

**Champs:**
- `cityId` (Long, requis) : ID numérique MS1 de la ville
- `villeId` (String, requis) : Identifiant MS1 de la ville en format texte (ex: "1", "2")
- `cityName` (String, requis) : Nom de la ville
- `synchroniseLe` (String ISO-8601 UTC, requis) : Date/heure de la synchronisation
- `nombrePrevisionsHoraires` (Integer, requis) : Nombre de prévisions horaires créées/mises à jour
- `nombrePrevisionsQuotidiennes` (Integer, requis) : Nombre de prévisions quotidiennes créées/mises à jour
- `occurredAt` (String ISO-8601 UTC, requis) : Timestamp de l'événement

**Exemple de code (publication):**
```java
@Service
@RequiredArgsConstructor
public class ForecastEventPublisher {
    private final RabbitTemplate rabbitTemplate;
    
    @Value("${app.rabbitmq.exchange}")
    private String exchange;
    
    @Value("${app.rabbitmq.routing-key.previsions-actualisees}")
    private String routingKey;
    
    public void publishPrevisionsActualisees(String villeId, String cityName, int nbHoraires, int nbQuotidiennes) {
        try {
            var event = PrevisionsActualiseesEvent.builder()
                .cityId(Long.parseLong(villeId))
                .villeId(villeId)
                .cityName(cityName)
                .synchroniseLe(Instant.now())
                .nombrePrevisionsHoraires(nbHoraires)
                .nombrePrevisionsQuotidiennes(nbQuotidiennes)
                .occurredAt(Instant.now())
                .build();
                
            rabbitTemplate.convertAndSend(exchange, routingKey, event);
            log.info("[MS3][RabbitMQ] Événement previsions.actualisees publié pour ville {}", villeId);
        } catch (Exception e) {
            // Ne pas faire échouer le traitement métier si RabbitMQ est down
            log.warn("[MS3][RabbitMQ] Impossible de publier previsions.actualisees: {}", e.getMessage());
        }
    }
}
```

---

## 📥 MS3 EST CONSOMMATEUR

### Événement: `location.deleted`

**Publié par:** MS1 (Location Service)

**Quand:** Une ville est supprimée du catalogue par un administrateur

**Routing Key:** `location.deleted`

**Queue MS3:** `ms3.location-deleted.queue` (durable, exclusive: false, autoDelete: false)

**Action MS3:** Supprimer toutes les prévisions (horaires, quotidiennes, configurations de sync, activités planifiées) liées à cette ville

**Payload attendu:**
```json
{
  "cityId": 1,
  "villeId": "1",
  "cityName": "Tunis",
  "occurredAt": "2026-12-21T09:15:00Z"
}
```

**Champs:**
- `cityId` (Long, requis) : ID numérique MS1 de la ville supprimée
- `villeId` (String, requis) : Même ID en format texte
- `cityName` (String, requis) : Nom de la ville supprimée
- `occurredAt` (String ISO-8601 UTC, requis) : Timestamp de la suppression

**Exemple de code (consommation):**
```java
@Component
@RequiredArgsConstructor
@Slf4j
public class LocationEventConsumer {
    private final PrevisionHoraireRepository horaireRepo;
    private final PrevisionQuotidienneRepository quotidienneRepo;
    private final ConfigurationSynchronisationRepository configRepo;
    private final ActivitePlanifieeRepository activiteRepo;
    
    @RabbitListener(queues = "${app.rabbitmq.queue.location-deleted}")
    public void onLocationDeleted(LocationDeletedEvent event) {
        // Idempotent: Ignore event if no ID provided
        if (event.getCityId() == null && event.getVilleId() == null) {
            log.warn("[MS3][RabbitMQ] location.deleted reçu sans ID – ignoré");
            return;
        }
        
        log.info("[MS3][RabbitMQ] Reçu location.deleted pour ville {} ({})", 
                event.getVilleId(), event.getCityName());
        
        try {
            String villeId = event.getVilleId() != null ? event.getVilleId() : String.valueOf(event.getCityId());
            
            // Supprimer toutes les données liées (idempotent - MongoDB deleteBy* doesn't fail if 0 docs)
            long deletedHoraires = horaireRepo.deleteByVilleId(villeId);
            long deletedQuotidiennes = quotidienneRepo.deleteByVilleId(villeId);
            long deletedConfigs = configRepo.deleteByVilleId(villeId);
            long deletedActivites = activiteRepo.deleteByVilleId(villeId);
            
            log.info("[MS3] Ville {} supprimée: {} horaires, {} quotidiennes, {} configs, {} activités",
                    villeId, deletedHoraires, deletedQuotidiennes, deletedConfigs, deletedActivites);
                    
        } catch (Exception e) {
            log.error("[MS3] Erreur lors du traitement de location.deleted: {}", e.getMessage());
            throw e; // Requeue si erreur (sauf si default-requeue-rejected=false)
        }
    }
}

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LocationDeletedEvent {
    private Long cityId;
    private String villeId;
    private String cityName;
    private Instant occurredAt;
}
```

---

## ⚙️ Configuration RabbitMQ

### application.properties

```properties
# RabbitMQ
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest
spring.rabbitmq.listener.simple.recovery-interval=30000
spring.rabbitmq.listener.simple.default-requeue-rejected=false

# Exchange et queues (contrat équipe)
app.rabbitmq.exchange=skycast.events
app.rabbitmq.routing-key.previsions-actualisees=previsions.actualisees
app.rabbitmq.queue.location-deleted=ms3.location-deleted.queue
app.rabbitmq.queue.atelier-notification=ms3.atelier-notification.queue
```

### RabbitMQConfig.java

```java
@Configuration
public class RabbitMQConfig {
    @Value("${app.rabbitmq.exchange}")
    private String exchange;
    
    @Value("${app.rabbitmq.queue.location-deleted}")
    private String locationDeletedQueue;
    
    @Value("${app.rabbitmq.queue.atelier-notification}")
    private String atelierNotificationQueue;
    
    // Exchange commun (contrat: durable=true, autoDelete=false)
    @Bean
    public TopicExchange skyCastExchange() {
        return new TopicExchange(exchange, true, false);
    }
    
    // Queue MS3 pour location.deleted
    @Bean
    public Queue locationDeletedQueue() {
        return QueueBuilder.durable(locationDeletedQueue).build();
    }
    
    // Binding: location.deleted → ms3.location-deleted.queue
    @Bean
    public Binding locationDeletedBinding(Queue locationDeletedQueue, TopicExchange skyCastExchange) {
        return BindingBuilder.bind(locationDeletedQueue)
                .to(skyCastExchange)
                .with("location.deleted");
    }
    
    // Queue MS3 pour atelier (communication inter-instances)
    @Bean
    public Queue atelierNotificationQueue() {
        return QueueBuilder.durable(atelierNotificationQueue).build();
    }
    
    // Converter JSON avec INFERRED type precedence
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        converter.setTypePrecedence(Jackson2JsonMessageConverter.TypePrecedence.INFERRED);
        return converter;
    }
}
```

---

## 🧪 Tests

### Test 1: Vérifier la configuration RabbitMQ

```bash
# RabbitMQ Management UI
http://localhost:15672
# Login: guest / guest

# Vérifier:
# 1. Exchanges → skycast.events existe (type: topic, durable)
# 2. Queues → ms3.location-deleted.queue existe (durable)
# 3. Exchange skycast.events → Bindings → ms3.location-deleted.queue avec routing key "location.deleted"
```

### Test 2: Publier previsions.actualisees

```bash
# Forcer une synchronisation
curl -X POST http://localhost:8033/api/admin/sync/1

# Vérifier dans RabbitMQ UI:
# Exchange: skycast.events → Publish message
# Routing key: previsions.actualisees
# → Le message doit être routé vers les queues MS5 et MS7
```

### Test 3: Consommer location.deleted

Dans RabbitMQ Management UI:
1. Aller dans **Queues** → `ms3.location-deleted.queue`
2. Cliquer sur **Publish message**
3. Payload:
```json
{
  "cityId": 999,
  "villeId": "999",
  "cityName": "Test Delete City",
  "occurredAt": "2026-12-21T10:00:00Z"
}
```
4. Publish

**Vérifier les logs MS3:** Le message doit être consommé et traité

---

## 📋 Règles Respectées

✅ Un seul exchange: `skycast.events`  
✅ Queue propre à MS3: `ms3.location-deleted.queue`  
✅ Routing keys en minuscules avec points  
✅ Messages JSON avec `occurredAt` (ISO-8601 UTC)  
✅ `@JsonIgnoreProperties(ignoreUnknown = true)` pour tolérance  
✅ `default-requeue-rejected=false` (message invalide ne boucle pas)  
✅ Publication non bloquante (WARN si RabbitMQ down)  
✅ Idempotence (même message deux fois = pas de doublon)  

---

## 🔗 Liens avec Autres Microservices

**MS3 interagit avec:**
- **MS1 (Location Service):** Consomme `location.deleted`, appelle `/cities/{cityId}` via OpenFeign
- **MS5 (Notification Service):** Publie `previsions.actualisees` pour notifications
- **MS7 (Analytics Service):** Publie `previsions.actualisees` pour historique

---

## 📞 Contact

**Responsable MS3:** Ilef  
**Microservice:** forecast-service  
**Port:** 8033  
**Repository:** `Backend/forecast-service/`
