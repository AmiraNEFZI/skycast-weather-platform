# MS7 - Weather History & Climate Analytics Service

Service d'historique météo et d'analyse climatique pour la plateforme SkyCast.

## Rôle

MS7 permet de :
- Stocker et gérer des observations météorologiques historiques par ville et date
- Importer automatiquement des données depuis Open-Meteo Archive et journaliser chaque import (audit, succès/échec)
- Calculer des statistiques, séries (températures, pluie, vent) et évolutions agrégées par jour, semaine ISO ou mois
- Établir des normales mensuelles (climatologie), des records absolus et des indicateurs agro-climatiques (jours chauds, gel, pluies intenses, sécheresses, vagues de chaleur, degrés-jours de croissance base 10)
- Comparer des périodes (ex: hiver 2023 vs hiver 2024)
- Comparer l'historique avec la météo actuelle (via MS3) et capturer la météo courante MS3 comme observation du jour (`sync-current`)
- Exporter l'historique d'une ville au format CSV

## Endpoints principaux

Préfixe : `/api/history` (GET : utilisateur authentifié ; POST/PUT/DELETE : rôle `admin`).

| Méthode | Endpoint | Rôle |
|---|---|---|
| GET | `/observations`, `/observations/{id}` | Liste filtrée/paginée et détail |
| POST/PUT/DELETE | `/observations`, `/observations/{id}` | CRUD admin (doublon ville+date → `409`) |
| DELETE | `/observations?villeId=` | Suppression de tout l'historique d'une ville |
| POST | `/import` | Import Open-Meteo Archive |
| GET | `/imports`, `/imports/{id}` | Journal d'audit des imports (filtres `villeId`, `statut`, chevauchement `from`/`to`) |
| GET | `/cities/{villeId}/temperatures`, `/rain`, `/wind` | Séries quotidiennes |
| GET | `/cities/{villeId}/stats` | Statistiques agrégées |
| GET | `/cities/{villeId}/compare` | Comparaison de deux périodes |
| GET | `/cities/{villeId}/vs-current` | Historique vs météo actuelle MS3 |
| GET | `/cities/{villeId}/evolution?from=&to=&granularite=DAY\|WEEK\|MONTH` | Évolution agrégée |
| GET | `/cities/{villeId}/climate-normals?from=&to=` | Normales mensuelles (12 mois) |
| GET | `/cities/{villeId}/records` | Records absolus sur tout l'historique |
| GET | `/cities/{villeId}/indicators?from=&to=` | Indicateurs agro-climatiques |
| GET | `/cities/{villeId}/export.csv?from=&to=` | Export CSV (bornes optionnelles) |
| POST | `/cities/{villeId}/sync-current` | Capture admin de la météo MS3 dans l'observation du jour |

## Port et nom Eureka

- **Port** : 9087
- **Nom Eureka** : `weather-history-service`

## Variables d'environnement

```bash
# Base PostgreSQL
DB_URL=jdbc:postgresql://localhost:5432/skycast_history
DB_USERNAME=postgres
DB_PASSWORD=          # À définir (OBLIGATOIRE)

# Keycloak
KEYCLOAK_ISSUER_URI=http://localhost:8080/realms/SkyCast
KEYCLOAK_JWK_SET_URI=http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs

# Eureka
EUREKA_URL=http://localhost:8761/eureka/

# RabbitMQ
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest

# Désactiver la sécurité en dev (optionnel)
SECURITY_ENABLED=false

# Vérification MS1 (optionnel, défaut false)
MS1_VERIFICATION_ENABLED=false
```

## Lancement dans la stack Docker SkyCast

À la racine du dépôt, le profil `ms7` lance PostgreSQL (base `skycast_history`), MS7, et
expose MS7 derrière la Gateway sur `/api/history/**` :

```bash
docker compose --profile ms7 up -d --build
```

Voir `MS7_INTEGRATION.md` et `docker/README.md` pour le détail de l'intégration.

## Lancement local

### Prérequis
- PostgreSQL avec base `skycast_history` créée
- Java 17
- RabbitMQ (optionnel en dev si désactivé)
- Eureka en cours d'exécution

`DB_USERNAME` est le rôle PostgreSQL utilisé pour la connexion; ce n'est pas forcément le propriétaire de la base.
`DB_PASSWORD` est le mot de passe de ce rôle, pas un mot de passe créé avec la base. La création de `skycast_history`
ne définit ni ne réinitialise ce mot de passe. Dans pgAdmin, définissez le mot de passe du rôle sous
**Login/Group Roles > postgres > Properties > Definition**, puis mettez le même mot de passe dans la variable
`DB_PASSWORD` de la configuration IntelliJ. Ne commitez pas ce mot de passe.

Si PostgreSQL écoute sur un autre port, adaptez `DB_URL`. Pour utiliser le profil local Spring, activez le profil
`local`; celui-ci utilise les mêmes variables `DB_URL`, `DB_USERNAME` et `DB_PASSWORD`.

### Services Docker locaux

Copiez `.env.example` vers `.env`, remplacez les valeurs d'exemple par des valeurs locales, puis lancez les services :

```powershell
Copy-Item .env.example .env
Copy-Item src\main\resources\application-local.example.properties src\main\resources\application-local.properties
docker compose up -d postgres
```

Dans IntelliJ, MS7 doit utiliser `DB_URL=jdbc:postgresql://localhost:5434/skycast_history`,
`DB_USERNAME=weather_user` et le même mot de passe que `MS7_POSTGRES_PASSWORD` dans `.env`.
Active le profil Spring `local`. Le profil garde Eureka actif et désactive la sécurité et RabbitMQ pour le lancement local.
Le fichier `.env` et `application-local.properties` sont ignorés par Git ; ne partage pas leurs valeurs.
Le mot de passe PostgreSQL n'est appliqué qu'à l'initialisation d'un volume neuf. Pour un volume déjà créé,
garde dans `.env` le mot de passe initial de ce volume ; ne supprime pas le volume pour résoudre une erreur de connexion.

### Build et démarrage

```powershell
# Build
.\mvnw.cmd clean package -DskipTests

# Lancer
.\mvnw.cmd spring-boot:run
```

## Exemples de requêtes

### Créer une observation (admin)

```powershell
# PowerShell
$body = @{
    villeId = "6"
    villeNom = "Sfax"
    dateObservation = "2024-12-25"
    tempMin = 8.5
    tempMax = 18.2
    tempMoy = 13.4
    precipitationMm = 0.0
    ventMaxKmh = 25.3
    humiditePct = 65.0
    source = "MANUEL"
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost:9087/api/history/observations" `
    -Method POST -Body $body -ContentType "application/json"
```

### Consulter les températures d'une ville

```powershell
Invoke-RestMethod -Uri "http://localhost:9087/api/history/cities/6/temperatures?from=2024-01-01&to=2024-12-31"
```

### Lister les observations avec filtres

```powershell
Invoke-RestMethod -Uri "http://localhost:9087/api/history/observations?villeId=6&from=2024-12-01&to=2024-12-31&page=0&size=10"
```

### Analyser le climat et exporter

```powershell
# Évolution mensuelle d'une année
Invoke-RestMethod -Uri "http://localhost:9087/api/history/cities/6/evolution?from=2024-01-01&to=2024-12-31&granularite=MONTH"

# Normales mensuelles sur plusieurs années
Invoke-RestMethod -Uri "http://localhost:9087/api/history/cities/6/climate-normals?from=2015-01-01&to=2024-12-31"

# Records absolus et indicateurs agro-climatiques
Invoke-RestMethod -Uri "http://localhost:9087/api/history/cities/6/records"
Invoke-RestMethod -Uri "http://localhost:9087/api/history/cities/6/indicators?from=2024-01-01&to=2024-12-31"

# Journal des imports (filtres optionnels villeId, statut, from, to)
Invoke-RestMethod -Uri "http://localhost:9087/api/history/imports?villeId=6&statut=SUCCESS&page=0&size=10"

# Export CSV et capture de la météo actuelle MS3 (admin)
Invoke-WebRequest -Uri "http://localhost:9087/api/history/cities/6/export.csv" -OutFile "historique-6.csv"
Invoke-RestMethod -Uri "http://localhost:9087/api/history/cities/6/sync-current" -Method POST
```

## Documentation complète

Voir **MS7_INTEGRATION.md** pour :
- Route Gateway à ajouter
- Contrat RabbitMQ (événement `location.deleted`)
- Dépendances (MS1, MS3, Open-Meteo Archive)
