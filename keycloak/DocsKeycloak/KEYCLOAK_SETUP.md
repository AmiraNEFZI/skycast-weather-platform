# Guide Keycloak SkyCast — travailler en équipe

Ce guide explique comment installer Keycloak, reproduire le realm `SkyCast` à l'identique, obtenir un token et sécuriser votre microservice. Suivez-le dans l'ordre : il est écrit pour être exécuté pas à pas.

## 0. Principe (à lire une fois)

- **Chaque membre de l'équipe lance son propre Keycloak** sur sa machine (`http://localhost:8080`), avec un realm `SkyCast` identique. Un token émis par la machine d'un camarade n'est pas valide chez vous : les clés de signature sont différentes.
- La **Gateway** (port 8085) et chaque **microservice** sont des *Resource Servers* : ils vérifient la signature du JWT grâce à l'adresse du realm (`issuer-uri`). **Ils n'ont besoin d'aucun secret.**
- Les rôles du realm sont `user` (utilisateur connecté) et `admin`. Dans Spring ils deviennent `ROLE_USER` et `ROLE_ADMIN`.
- L'identifiant d'un utilisateur dans nos services est le champ `sub` du token. Il est différent sur chaque machine : ne l'écrivez jamais en dur dans le code.
- **Aucun secret dans Git** : ni mot de passe, ni token, ni `client_secret`.

| Élément | Valeur |
|---|---|
| Keycloak | `http://localhost:8080` (toujours `localhost`, jamais `127.0.0.1`) |
| Realm | `SkyCast` |
| Issuer | `http://localhost:8080/realms/SkyCast` |
| Gateway | `http://localhost:8085` |
| Version de référence de Keycloak | **26.8.2**  |

## 1. Prérequis

1. **Java** : Keycloak 26 fonctionne avec JDK 17, 21 ou 25. Vérifiez avec `java -version` dans un terminal.
2. **Port 8080 libre.** Si un autre programme l'utilise (Tomcat de XAMPP, autre service), arrêtez-le. Pour savoir qui l'occupe :
   ```
   netstat -ano | findstr :8080
   ```
   Le dernier nombre de la ligne `LISTENING` est le PID ; identifiez-le dans le Gestionnaire des tâches avant d'arrêter quoi que ce soit. N'arrêtez pas tous les `java.exe` : ils peuvent être vos propres services.
3. Pas besoin de MySQL ni de RabbitMQ pour faire tourner Keycloak.

## 2. Installer et démarrer Keycloak (Windows, archive ZIP)

1. Téléchargez la **même version que celle indiquée plus haut** (distribution ZIP) sur <https://www.keycloak.org/downloads>.
2. Décompressez dans un dossier court, sans espaces, par exemple `C:\keycloak\keycloak-26.8.2`.
3. Ouvrez un terminal dans ce dossier, puis :
   ```
   bin\kc.bat start-dev
   ```
4. Attendez la ligne indiquant que Keycloak est démarré, puis ouvrez <http://localhost:8080>.
5. Au premier démarrage, Keycloak affiche un formulaire pour **créer le compte administrateur** : choisissez un nom et un mot de passe **à vous** (c'est l'administrateur du realm `master`, il ne sert qu'à configurer).
6. Ouvrez ensuite la console : <http://localhost:8080/admin>.
7. **Laissez cette fenêtre de terminal ouverte** tant que vous travaillez. `Ctrl+C` arrête Keycloak. Les données sont dans le dossier `data\` de Keycloak : ne le supprimez pas.

## 3. Importer le realm SkyCast

Le fichier `keycloak/skycast-realm.json` du dépôt contient le realm, les rôles et les clients (sans utilisateurs ni secrets).

1. Console d'administration, connecté au realm `master`.
2. Menu déroulant du realm en haut à gauche → **Create realm**.
3. **Resource file** → **Browse** → choisissez `keycloak/skycast-realm.json` → **Create**.
4. Vérifiez : <http://localhost:8080/realms/SkyCast/.well-known/openid-configuration> doit afficher du JSON contenant `"issuer":"http://localhost:8080/realms/SkyCast"`.
5. **Régénérez les secrets** des clients confidentiels (`gateway`, `irrigation-service`) : *Clients* → le client → onglet **Credentials** → **Regenerate**. Les exports masquent les secrets, on ne sait pas toujours ce que contient le client après import. Ce secret ne sert qu'à vos tests Postman avec ces clients ; **ne le copiez nulle part dans le dépôt**.
6. Si l'import échoue ou si un réglage vous semble manquant, configurez à la main avec la section 5.

## 4. Créer les utilisateurs de test

Les utilisateurs ne sont pas dans le fichier d'import. Dans le realm **SkyCast** : *Users* → **Create new user**.

| Utilisateur | Rôle à attribuer | Usage |
|---|---|---|
| `farmer1` | `user` | agriculteur de test |
| `farmer2` | `user` | 2ᵉ utilisateur, pour tester qu'on ne voit pas les données d'un autre |
| `amira.admin` | `admin` | administrateur de test |

Pour chacun :
1. Renseignez **Username**, **Email**, **First name**, **Last name** (obligatoires, sinon la connexion échoue avec « Account is not fully set up »).
2. **Email verified : ON** → **Create**.
3. Onglet **Credentials** → **Set password** → choisissez votre mot de passe, **Temporary : OFF**.
4. Onglet **Role mapping** → **Assign role** → filtre « Filter by realm roles » → cochez `user` ou `admin` → **Assign**.

Le mot de passe est choisi par chacun et reste local. Il n'est jamais écrit dans Git, ni dans un message de groupe.

## 5. Configuration du realm (référence et vérification)

À utiliser pour vérifier l'import, ou pour tout configurer à la main si besoin.

**Realm** : nom exact `SkyCast`.

**Rôles du realm** (*Realm roles*) : `user`, `admin`.

**Clients** (*Clients* → *Create client*) :

| Client ID | Type | Réglages |
|---|---|---|
| `skycast-frontend` | Public (*Client authentication* : OFF) | Seul *Standard flow* coché ; **Direct access grants décoché** (le front ne doit jamais utiliser le mot de passe directement). Valid redirect URIs : `http://localhost:4200/*`. Valid post logout redirect URIs : `http://localhost:4200/*`. Web origins : `http://localhost:4200`. Onglet *Settings* → *Capability config* → **Require PKCE : ON** (si une liste *PKCE Method* apparaît, choisir `S256`). Dans les versions plus anciennes de Keycloak, ce réglage est dans *Advanced → Advanced settings* sous le nom *Proof Key for Code Exchange Code Challenge Method* (valeur `S256`). |
| `skycast-postman` | Public (*Client authentication* : OFF) | Seul *Direct access grants* coché (décochez *Standard flow*). **Usage : tests Postman en développement uniquement.** |
| `gateway` | Confidential (*Client authentication* : ON) | *Standard flow* + *Service accounts roles*. Root URL : `http://localhost:8085`. |
| `irrigation-service` | Confidential | *Standard flow* + *Direct access grants* + *Service accounts roles*. Root URL : `http://localhost:9082`. |

**Durée du token** (facultatif, plus confortable en développement) : *Realm settings* → *Tokens* → **Access Token Lifespan : 30 minutes**.

## 6. Obtenir un token avec Postman

Requête : `POST http://localhost:8080/realms/SkyCast/protocol/openid-connect/token`

Corps, type **x-www-form-urlencoded** :

| Clé | Valeur |
|---|---|
| `grant_type` | `password` |
| `client_id` | `skycast-postman` |
| `username` | votre utilisateur (`farmer1`, `amira.admin`…) |
| `password` | son mot de passe |

La réponse contient `access_token`. Utilisez-le dans vos requêtes : **Authorization → Bearer Token**, ou l'en-tête `Authorization: Bearer <token>`.

Conseils :
- Stockez le token dans une **variable d'environnement** Postman (`{{token}}`) alimentée par un script de test, et non en clair dans la requête : Postman synchronise les requêtes avec l'espace d'équipe.
- Mots de passe et secrets : champ **Current value** de la variable uniquement, jamais *Initial value*.
- Ne collez jamais un token dans une conversation, un ticket ou un site tiers.
- Pour voir les rôles contenus dans un token sans outil externe : console Keycloak → *Clients* → `skycast-postman` → *Client scopes* → **Evaluate** → choisissez l'utilisateur → **Generated access token** → cherchez `realm_access` → `roles`.

## 7. Démarrer et appeler les services

**Ordre de démarrage** : MySQL → RabbitMQ → Keycloak → Eureka → vos microservices → Gateway.

Tous les appels passent par la Gateway : `http://localhost:8085/api/...`, avec le token.

| Appel | Résultat attendu |
|---|---|
| Sans token (route non publique) | **401** |
| Token valide mais rôle insuffisant (ex. `farmer1` sur une route admin) | **403** |
| Token valide avec le bon rôle | **200** (ou 201) |

**Travailler sans Keycloak (temporaire).** La Gateway a un interrupteur `skycast.security.enabled`. Pour la désactiver **sans modifier le fichier de propriétés** : dans IntelliJ, *Run → Edit Configurations* → votre configuration de la Gateway → *Environment variables* → `SKYCAST_SECURITY_ENABLED=false`. La Gateway n'exige alors plus de token. Un microservice déjà sécurisé continue, lui, d'en exiger un. **Ne commitez jamais la valeur `false`.**

## 8. Sécuriser votre microservice

Modèle à copier : le microservice **irrigation-service** (Spring MVC, Spring Boot 4).

1. **Dépendances (`pom.xml`)**, selon la version de Spring Boot de votre projet :
   - Spring Boot 4.x : `spring-boot-starter-security` et `spring-boot-starter-security-oauth2-resource-server`.
   - Spring Boot 3.x : `spring-boot-starter-security` et `spring-boot-starter-oauth2-resource-server`.
   Ne changez ni le parent ni les versions.
2. **Propriétés (`application.properties`)** :
   ```
   spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8080/realms/SkyCast
   spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/SkyCast/protocol/openid-connect/certs
   ```
3. **Copiez ces fichiers depuis irrigation-service** (dossier `Backend/irrigation-service/src/main/java/tn/esprit/irrigation/`) et adaptez le package :
   - `config/KeycloakJwtConverter.java` : transforme les rôles Keycloak en `ROLE_USER` / `ROLE_ADMIN`.
   - `config/SecurityConfig.java` : règles d'accès. **Adaptez les routes** à votre service (lesquelles sont publiques, utilisateur, admin).
   - `util/SecurityUtil.java` : `getCurrentUserId()` renvoie le `sub` du JWT, `requireAdmin()` renvoie 403 si l'utilisateur n'est pas admin.
4. **Identité** : n'utilisez plus d'en-têtes `X-User-Id` / `X-User-Role` ni de valeur en dur. L'utilisateur courant vient du token.
5. Si votre service est **réactif (WebFlux)**, ne copiez pas le `SecurityConfig` d'irrigation-service : prenez comme modèle celui de la Gateway (`@EnableWebFluxSecurity`).
6. **Testez** les trois cas du tableau de la section 7 (sans token, mauvais rôle, bon rôle) avant de pousser.

Les ateliers du cours (sécurisation d'un microservice, sécurisation d'une Gateway) décrivent la même démarche.

## 9. Front Angular

Le front se connectera avec `keycloak-js` et le client `skycast-frontend`. Après le prochain push du front, lancez `npm install` dans le dossier `Frontend` pour récupérer la nouvelle dépendance.

## 10. Dépannage

| Symptôme | Cause probable | Solution |
|---|---|---|
| Keycloak ne démarre pas, « port already in use » | Port 8080 occupé | Section 1, point 2 |
| `invalid_grant` (« Account is not fully set up ») | Profil incomplet ou mot de passe temporaire | Renseigner email, prénom, nom, *Email verified* ON, mot de passe *Temporary* OFF |
| `unauthorized_client` | *Direct access grants* désactivé sur le client | L'activer, ou utiliser `skycast-postman` |
| `invalid_client` | Mauvais ou ancien `client_secret` | Utiliser `skycast-postman` (sans secret) ou régénérer le secret |
| 401 alors que le token est récent | Token expiré, ou token obtenu avec `127.0.0.1` au lieu de `localhost` | Redemander un token via `localhost` |
| 401 sur toutes les routes juste après le démarrage | Keycloak n'était pas encore lancé quand le service a reçu sa première requête | Démarrer Keycloak, puis refaire la requête |
| 403 | Le rôle n'est pas dans le token | *Evaluate* (section 6) ; vérifier *Role mapping* de l'utilisateur |
| Erreur CORS dans la console du navigateur | Configuration CORS de la Gateway | Prévenir Amira avec le message exact |
| « Invalid redirect URI » à la connexion du front | Réglage du client `skycast-frontend` | Section 5 |
| L'import dit que le realm existe déjà | Realm `SkyCast` déjà créé | Ne pas réimporter ; vérifier avec la section 5 |

## 11. Règles d'équipe

1. **Aucun secret dans Git** : mots de passe, tokens, `client_secret`. Si l'un d'eux a été commité par erreur, prévenez immédiatement l'équipe : il faut le changer, pas seulement le supprimer du dépôt.
2. Le nom du realm, les rôles et les clients ne changent pas sans en parler à Amira. Si le realm est modifié, c'est Amira qui ré-exporte `keycloak/skycast-realm.json` et le pousse.
3. Chacun lance son propre Keycloak local ; on ne se passe pas de tokens.
4. Avant de pousser un microservice sécurisé : compilation OK, trois cas de test OK.
5. En cas de doute sur une erreur, copiez le **message exact** (sans token ni mot de passe) pour demander de l'aide.
