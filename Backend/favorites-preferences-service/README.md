# Favorites & Preferences Service (MS4)

Microservice pour gérer les **villes favorites** et les **préférences utilisateur** du projet SkyCast.

## Architecture

- **Framework**: Spring Boot 3.2
- **Base de données**: MySQL (DDL auto avec Hibernate)
- **Authentification**: Keycloak + OAuth2 JWT
- **Port**: 8084
- **Context Path**: `/api`

## Configuration

### Database

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/skycast_favorites?createDatabaseIfNotExist=true&serverTimezone=UTC
    username: root
    password: root
```

### Keycloak

```yaml
spring.security.oauth2.resourceserver.jwt.issuer-uri: http://localhost:8080/realms/skycast
spring.security.oauth2.resourceserver.jwt.jwk-set-uri: http://localhost:8080/realms/skycast/protocol/openid-connect/certs
```

## Lancer l'application

```bash
mvn spring-boot:run
# ou
mvn clean package
java -jar target/favorites-preferences-service-1.0.0.jar
```

## Base de données

### Tables

#### `favorites`
Stocke les villes favorites des utilisateurs.

| Colonne | Type | Contraintes |
|---------|------|-------------|
| id | BIGINT | PK AUTO |
| user_id | VARCHAR(255) | NOT NULL |
| city_id | BIGINT | NOT NULL |
| city_name | VARCHAR(255) | Nullable |
| country | VARCHAR(255) | Nullable |
| alias | VARCHAR(50) | Nullable |
| position | INT | NOT NULL, >= 1 |
| is_default | BOOLEAN | NOT NULL, DEFAULT false |
| created_at | TIMESTAMP | NOT NULL |

**Index unique**: (user_id, city_id)

#### `user_preferences`
Stocke les préférences de chaque utilisateur.

| Colonne | Type | Défaut |
|---------|------|--------|
| user_id | VARCHAR(255) | PK |
| temperature_unit | VARCHAR(50) | celsius |
| wind_speed_unit | VARCHAR(50) | kmh |
| language | VARCHAR(50) | fr |
| theme | VARCHAR(50) | light |
| notifications_enabled | BOOLEAN | true |
| default_city_id | BIGINT | NULL |
| updated_at | TIMESTAMP | Auto |

## API Endpoints

### 1. UTILISATEUR - Favoris

#### GET /api/users/me/favorites
Liste tous les favoris de l'utilisateur (triés par position).

**Response (200):**
```json
[
  {
    "id": 1,
    "cityId": 100,
    "cityName": "Paris",
    "country": "France",
    "alias": "Mon préféré",
    "position": 1,
    "isDefault": true,
    "createdAt": "2024-11-26T10:30:00Z"
  }
]
```

#### POST /api/users/me/favorites
Ajoute un nouveau favori.

**Request:**
```json
{
  "cityId": 100,
  "cityName": "Paris",
  "country": "France",
  "alias": "Mon préféré",
  "position": 1
}
```

**Response (201):** Retourne le favori créé + header `Location`
**Erreurs:**
- 409: Favori existe déjà ou limite atteinte (max 20)
- 400: Validation échouée

#### GET /api/users/me/favorites/{favoriteId}
Récupère un favori spécifique.

**Response (200):** Objet favori

#### PUT /api/users/me/favorites/{favoriteId}
Modifie un favori (alias et/ou position).

**Request:**
```json
{
  "alias": "Nouveau nom",
  "position": 2
}
```

**Response (200):** Objet favori mis à jour

#### DELETE /api/users/me/favorites/{favoriteId}
Supprime un favori.

**Response (204):** No Content

#### PUT /api/users/me/favorites/{favoriteId}/default
Définit un favori comme défaut.

**Response (200):** Objet favori

---

### 2. UTILISATEUR - Préférences

#### GET /api/users/me/preferences
Récupère les préférences (retourne les défauts si inexistantes).

**Response (200):**
```json
{
  "temperatureUnit": "celsius",
  "windSpeedUnit": "kmh",
  "language": "fr",
  "theme": "light",
  "notificationsEnabled": true,
  "defaultCityId": null,
  "updatedAt": "2024-11-26T10:30:00Z"
}
```

#### PUT /api/users/me/preferences
Met à jour les préférences (crée si inexistantes).

**Request:**
```json
{
  "temperatureUnit": "fahrenheit",
  "windSpeedUnit": "mph",
  "language": "en",
  "theme": "dark",
  "notificationsEnabled": false
}
```

**Response (200):** Objet préférences

#### DELETE /api/users/me/preferences
Réinitialise les préférences aux défauts.

**Response (200):** OK

---

### 3. ADMIN - Favoris

#### GET /api/admin/favorites?userId=&cityId=
Liste tous les favoris (filtrable).

**Response (200):** Tableau de favoris

#### POST /api/admin/users/{userId}/favorites
Crée un favori pour un utilisateur.

**Response (201):** Favori créé

#### GET /api/admin/users/{userId}/favorites
Liste les favoris d'un utilisateur.

**Response (200):** Tableau de favoris

#### GET /api/admin/users/{userId}/favorites/{favoriteId}
Récupère un favori d'un utilisateur.

**Response (200):** Objet favori

#### PUT /api/admin/users/{userId}/favorites/{favoriteId}
Modifie un favori d'un utilisateur.

**Response (200):** Favori mis à jour

#### DELETE /api/admin/users/{userId}/favorites/{favoriteId}
Supprime un favori d'un utilisateur.

**Response (204):** No Content

---

### 4. ADMIN - Préférences

#### GET /api/admin/users/{userId}/preferences
Récupère les préférences d'un utilisateur.

**Response (200):** Objet préférences

#### PUT /api/admin/users/{userId}/preferences
Met à jour les préférences d'un utilisateur.

**Response (200):** Préférences mises à jour

#### DELETE /api/admin/users/{userId}/preferences
Réinitialise les préférences d'un utilisateur.

**Response (200):** OK

---

## Contraintes métier

### Favoris
- **Max 20 favoris par utilisateur** → 409 Conflict
- **Unicité (userId, cityId)** → 409 Conflict
- **Position croissante** à partir de 1
- **Un seul favori par défaut** par utilisateur
- **Reorder automatique** à la suppression

### Préférences
- **Une seule fiche par utilisateur** (clé primaire = userId)
- **Pas de création automatique** → GET retourne les défauts si inexistantes
- **Création à la première modification**
- **Validation des valeurs** (énums)

### Authentification
- Tous les endpoints `/api/users/me/**` → Authentification requise
- Endpoints `/api/admin/**` → Rôle ADMIN requis
- userId extrait du JWT (`sub` claim)

## Validation avec MS1

Lors de l'ajout d'un favori, MS4 valide le `cityId` avec:
```
GET /api/locations/cities/{id}  (MS1)
```

Si la ville n'existe pas → 400 Bad Request.

## Développement

### Structures du projet
```
src/main/java/com/skycast/favoritespreferences/
├── controller/          # Endpoints REST
├── service/            # Logique métier
├── repository/         # Accès DB
├── entity/             # JPA Entities
├── dto/                # Data Transfer Objects
├── exception/          # Exceptions personnalisées
├── security/           # Keycloak + JWT
└── FavoritesPreferencesApplication.java

src/main/resources/
└── application.yml     # Configuration
```

### Dépendances clés
- `spring-boot-starter-web`: REST
- `spring-boot-starter-data-jpa`: JPA/Hibernate
- `mysql-connector-j`: MySQL Driver
- `spring-boot-starter-oauth2-resource-server`: OAuth2/JWT
- `lombok`: Réduction du boilerplate

## Logs

Configuration dans `application.yml`:
```yaml
logging:
  level:
    com.skycast: DEBUG
    org.springframework.security: DEBUG
```

## Notes

- Pas de table utilisateur dans MS4 (l'auth est gérée par Keycloak)
- Pas de fournisseur externe (seulement MS1 en interne)
- cityId et defaultCityId sont des références logiques (pas de FK)
- Toutes les dates sont en UTC (ISO 8601)
