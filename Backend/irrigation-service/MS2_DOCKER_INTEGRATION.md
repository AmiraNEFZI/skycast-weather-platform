# MS2 - Irrigation Service - Guide d'intégration Docker

## Vue d'ensemble
Service de gestion des parcelles agricoles, irrigation et bilans hydriques.  
Communique avec MS1 (villes), MS3 (météo), Eureka, RabbitMQ et Keycloak.

## Construction

### 1. Build du JAR
```bash
cd Backend/irrigation-service
.\mvnw.cmd clean package -DskipTests
```

Le fichier JAR sera généré dans `target/irrigation-service-0.0.1-SNAPSHOT.jar`.

### 2. Build de l'image Docker
```bash
docker build -t <votre-compte-dockerhub>/skycast-irrigation:1.0 -f Dockerfile .
```

Puis pousser l'image :
```bash
docker push <votre-compte-dockerhub>/skycast-irrigation:1.0
```

## Variables d'environnement

Ajouter ces variables dans le fichier `.env` de la plateforme (sans valeurs réelles commitées) :

```env
# MS2 - Irrigation Service
MS2_IMAGE=your-dockerhub-account/skycast-irrigation:1.0
MS2_PORT=9082

# Base MySQL dédiée à MS2
MS2_DB_NAME=skycast_irrigation
MS2_DB_USERNAME=root
MS2_DB_PASSWORD=    # À DÉFINIR (jamais de valeur par défaut)

MS2_DB_URL=jdbc:mysql://ms2-mysql:3306/skycast_irrigation?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC

# Données de démonstration (optionnel)
MS2_SEED_ENABLED=false
MS2_SEED_OWNER_ID=demo-farmer
MS2_SEED_OWNER_NAME=Agriculteur démo
MS2_SEED_CITY_IDS=1,2,6,3

# Infrastructure partagée (noms de services du compose commun)
RABBITMQ_HOST=rabbitmq
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest
EUREKA_URL=http://eureka-server:8761/eureka/

# L'issuer correspond aux tokens obtenus depuis Windows ; 8180 est le port exposé sur Windows.
KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/SkyCast
# Le conteneur irrigation récupère les clés via le réseau Docker sur le port interne 8080.
KEYCLOAK_JWK_SET_URI=http://keycloak:8080/realms/SkyCast/protocol/openid-connect/certs
```

## Ports utilisés

- **9082** : API REST du service (exposition publique)
- **3306** : MySQL (interne uniquement, pas d'exposition)

## Dépendances

### Services requis
1. **Eureka** : Découverte de services (MS1, MS3)
2. **RabbitMQ** : Messaging asynchrone
   - Exchange : `skycast.events`
   - Queue consommée : `irrigation.location.deleted.queue` (depuis MS1)
   - Events publiés : `irrigation.bilan.computed`, `irrigation.restriction.published`, `irrigation.reserve.low`
3. **Keycloak >= 26.8.2** : Authentification OAuth2 (realm SkyCast)
4. **MS1 (location-service)** : Résolution/validation des villes
5. **MySQL 8.0** : Base de données dédiée

### APIs externes
- **Open-Meteo API** : Données météorologiques (ET0, pluie) - pas de configuration requise

## Healthcheck

Le service expose `/actuator/health` pour vérifier son état.

## Notes importantes

- Le service crée automatiquement la base `skycast_irrigation` si elle n'existe pas
- Les données de démonstration sont créées au démarrage si `MS2_SEED_ENABLED=true`
- Le scheduler de calcul des bilans s'exécute quotidiennement à 5h00 (configurable via CRON)
- La purge des anciens bilans s'exécute à 5h30 (90 jours de rétention par défaut)

## Intégration dans le compose principal

Fusionner le contenu de `docker-compose.ms2.yml` dans le `docker-compose.yml` de la plateforme,
en ajustant les réseaux si nécessaire.

