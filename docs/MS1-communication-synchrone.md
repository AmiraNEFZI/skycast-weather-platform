# Communication synchrone MS4 → MS1 : guide pour MS1

Pour Ahmed (MS1, `location-service`). Côté MS4 (`favorites-preferences-service`), le code est fait.
**Aucun code de MS1 n'a été modifié.** Ce guide se base sur la branche `ahmed` (commit du 11/12/2026).

## 1. Le scénario

Quand un utilisateur ajoute une ville en favori, MS4 demande à MS1 si cette ville existe et **attend la réponse** avant d'enregistrer.

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant M4 as MS4 (8084)
    participant E as Eureka (8761)
    participant M1 as MS1 (8081)
    M4->>E: Où est MS1 ? (au démarrage, puis toutes les 30 s)
    E-->>M4: Adresse de MS1
    U->>M4: POST /api/users/me/favorites {cityId: 1, position: 1}
    M4->>M1: GET /cities/1 (OpenFeign)
    alt ville trouvée
        M1-->>M4: 200 + ville (JSON)
        M4-->>U: 201 Created
    else ville inconnue
        M1-->>M4: 404
        M4-->>U: 404 Not Found
    end
```

## 2. Ce que MS4 attend de MS1

| Élément | Valeur attendue | Dans la branche `ahmed` |
|---|---|---|
| Nom Eureka | `MS1` (`spring.application.name=ms1`) | ✅ |
| Client Eureka | `spring-cloud-starter-netflix-eureka-client` | ✅ |
| Endpoint | `GET /cities/{cityId}` | ✅ `CityController` |
| Ville inconnue | `404 Not Found` | ✅ `GlobalExceptionHandler` |
| Accès | Sans jeton (MS4 n'envoie pas de JWT à MS1) | ✅ pas de sécurité dans MS1 |

**Il n'y a donc rien à coder dans MS1.**

Réponse JSON attendue (`CityResponse`) :

```json
{
  "id": 1,
  "name": "Tunis",
  "latitude": 36.8,
  "longitude": 10.18,
  "countryId": 1,
  "timezoneId": 1
}
```

## 3. À ne pas changer sans prévenir MS4

- le nom `spring.application.name=ms1` ;
- le chemin `/cities/{cityId}` (par exemple, ajouter un préfixe `/api` casserait l'appel) ;
- les champs `id` et `name` du JSON ;
- l'accès sans jeton. Si Keycloak est ajouté à MS1, MS4 devra transmettre le JWT. Sinon MS1 répondra 401 et MS4 renverra 503.

## 4. Démarrer MS1

1. Démarrer PostgreSQL et créer la base `skycast_location` (Flyway crée les tables).
2. Démarrer Eureka (port 8761).
3. Dans le dossier de MS1, définir le mot de passe PostgreSQL, puis lancer le service :

```powershell
$env:DB_PASSWORD="mot_de_passe_postgres"
```

```powershell
.\mvnw.cmd spring-boot:run
```

4. Vérifier que `MS1` apparaît sur <http://localhost:8761>.

## 5. Tester MS1 seul

1. Ajouter une ville dans la base et noter son `id` : `GET http://localhost:8081/cities?name=Tunis`
2. Lire cette ville : `GET http://localhost:8081/cities/{id}` → **200**
3. Lire une ville inconnue : `GET http://localhost:8081/cities/999999` → **404**

## 6. Tester MS4 → MS1

Démarrer aussi MongoDB, RabbitMQ, Keycloak et MS4. Attendre environ 30 s que MS4 voie MS1 dans Eureka.
Toutes les requêtes vers MS4 demandent un jeton Keycloak (`Authorization: Bearer ...`).

| N° | Scénario | Requête | Résultat |
|---|---|---|---|
| 1 | Démonstration de l'appel | `GET http://localhost:8084/api/users/me/favorites/city/{id}` | 200 + ville de MS1 |
| 2 | Ajouter une ville existante | `POST http://localhost:8084/api/users/me/favorites` `{"cityId": id, "position": 1}` | 201 |
| 3 | Ajouter la même ville | même requête | 409 |
| 4 | Ajouter une ville inconnue | `{"cityId": 999999, "position": 1}` | 404 |
| 5 | Arrêter MS1, puis ajouter une autre ville | `{"cityId": 888888, "position": 1}` | 503 |

La console de MS4 affiche chaque appel : `---> GET http://MS1/cities/1`.

Autre erreur gérée par MS4 : si le JSON de MS1 est illisible, la réponse est **502 Bad Gateway**.

## 7. Où est le code dans MS4

| Fichier | Rôle |
|---|---|
| `client/LocationClient.java` | Client OpenFeign `@FeignClient(name = "MS1")` |
| `dto/CityDto.java` | Ville reçue de MS1 |
| `service/LocationService.java` | Appelle le client |
| `service/FavoriteService.java` | Vérifie la ville avant d'enregistrer (utilisateur et admin) |
| `exception/GlobalExceptionHandler.java` | Erreurs 404, 502 et 503 |

`application.properties` de MS4 n'est pas suivi par Git. Lignes à avoir en local :

```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka/
eureka.instance.prefer-ip-address=true
ms1.location-service.validation-enabled=true
spring.cloud.openfeign.client.config.default.logger-level=basic
logging.level.com.skycast.favoritespreferences.client=DEBUG
spring.cloud.openfeign.client.config.default.connect-timeout=3000
spring.cloud.openfeign.client.config.default.read-timeout=5000
```

Pour travailler sur MS4 sans MS1 : `ms1.location-service.validation-enabled=false`.
