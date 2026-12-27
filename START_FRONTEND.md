# Guide: Démarrer le Frontend SkyCast

## ✅ Prérequis

Avant de démarrer le frontend, assurez-vous que ces services sont en cours d'exécution:

### 1. Infrastructure (Docker)
```cmd
docker-compose up -d mongodb rabbitmq keycloak
```

Vérifier que les services démarrent:
- MongoDB: http://localhost:27017
- RabbitMQ: http://localhost:15672 (guest/guest)
- Keycloak: http://localhost:8080

**IMPORTANT:** Keycloak prend environ 30-60 secondes à démarrer. Attendez jusqu'à ce que vous puissiez accéder à http://localhost:8080

### 2. Backend Services (IntelliJ)

Démarrez dans cet ordre:

1. **Eureka** (port 8761)
   - Backend/eureka
   - Vérifier: http://localhost:8761

2. **MS1 - Location Service** (port 8081)
   - Backend/location-service
   - PostgreSQL doit être démarré
   - Vérifier: http://localhost:8081/actuator/health

3. **MS3 - Forecast Service** (port 8084)
   - Backend/forecast-service
   - Vérifier: http://localhost:8084/actuator/health

4. **Gateway** (port 8085)
   - Backend/Getway/Getway
   - Vérifier: http://localhost:8085/actuator/health

**Optionnel (selon les fonctionnalités à tester):**
- MS4 - Favorites/Preferences Service (si disponible)
- MS5 - Irrigation Service (si disponible)

### 3. Vérifier Eureka Dashboard
Ouvrir http://localhost:8761 et vérifier que ces services sont enregistrés:
- GATEWAY
- FORECAST-SERVICE (peut avoir 2 instances)
- MS1

## 🚀 Démarrer le Frontend

### Option 1: Ligne de commande (Recommandé)
```cmd
cd Frontend
npm start
```

Le serveur de développement démarre sur **http://localhost:4200**

### Option 2: IntelliJ/VSCode
1. Ouvrir le dossier Frontend dans votre IDE
2. Ouvrir un terminal intégré
3. Lancer `npm start`

## 🌐 Accéder à l'Application

1. Ouvrir votre navigateur: **http://localhost:4200**

2. Vous serez redirigé vers Keycloak pour l'authentification

3. **Première connexion - Créer un compte:**
   - Cliquer sur "Register"
   - Remplir le formulaire
   - Se connecter avec vos identifiants

4. **Utilisateur de test (si déjà configuré dans Keycloak):**
   - Username: `test@skycast.tn`
   - Password: `test123`

## 📋 Fonctionnalités à Tester

### 1. Recherche de Villes (MS1)
- Barre de recherche
- Recherche par nom (ex: "Tunis", "Sousse")
- Affichage des résultats

### 2. Prévisions Météo (MS3)
- Prévisions horaires pour une ville
- Prévisions quotidiennes (7 jours)
- Affichage température, pluie, conditions

### 3. Favoris (MS4 - si disponible)
- Ajouter une ville en favoris
- Gérer les favoris
- Ville par défaut

### 4. Préférences Utilisateur (MS4 - si disponible)
- Unité de température (Celsius/Fahrenheit)
- Langue (FR/EN)
- Thème (Light/Dark)

### 5. Irrigation (MS5 - si disponible)
- Calendrier d'irrigation
- Recommandations basées sur la météo

## 🔧 Résolution de Problèmes

### Frontend ne démarre pas
```cmd
cd Frontend
npm install
npm start
```

### Erreur "Keycloak not available"
Vérifier que Keycloak est démarré et accessible:
```cmd
curl http://localhost:8080/realms/SkyCast
```

Si pas de réponse, démarrer Keycloak:
```cmd
docker-compose up -d keycloak
```

Attendre 60 secondes puis réessayer.

### Erreur 401/403 sur les APIs
- Vérifier que vous êtes bien connecté via Keycloak
- Vérifier que le token n'est pas expiré (rafraîchir la page)
- Vérifier les logs du Gateway pour voir les erreurs

### Pas de données de prévisions
Vérifier que MS3 a des données:
```cmd
curl http://localhost:8084/api/forecasts/horaires/1
```

Si vide, synchroniser manuellement:
```cmd
curl -X POST http://localhost:8084/api/admin/sync/1
```

### Gateway ne route pas correctement
Vérifier que le Gateway est enregistré dans Eureka: http://localhost:8761

Vérifier les routes Gateway:
```cmd
curl http://localhost:8085/actuator/gateway/routes
```

## 📊 URLs Utiles

| Service | URL | Description |
|---------|-----|-------------|
| Frontend | http://localhost:4200 | Application Angular |
| Keycloak | http://localhost:8080 | Authentification |
| Eureka | http://localhost:8761 | Service Discovery |
| Gateway | http://localhost:8085 | API Gateway |
| MS1 (Locations) | http://localhost:8081 | Service Villes |
| MS3 (Forecasts) | http://localhost:8084 | Service Prévisions |
| RabbitMQ UI | http://localhost:15672 | Message Broker (guest/guest) |

## 🎯 Workflow de Test Complet

1. ✅ Démarrer tous les services backend
2. ✅ Vérifier Eureka (tous les services UP)
3. ✅ Démarrer le frontend (`npm start`)
4. ✅ Ouvrir http://localhost:4200
5. ✅ Se connecter via Keycloak
6. ✅ Rechercher une ville (ex: "Tunis")
7. ✅ Voir les prévisions météo
8. ✅ Ajouter en favoris
9. ✅ Tester les autres fonctionnalités

## 📝 Notes

- Le frontend utilise **Angular 22** avec **Keycloak-js** pour l'authentification
- Toutes les requêtes passent par le Gateway (port 8085)
- Les tokens JWT sont gérés automatiquement par Keycloak
- Le hot-reload est activé en mode développement

## 🆘 Besoin d'Aide?

Vérifier les logs:
- **Frontend:** Terminal où `npm start` est lancé
- **Gateway:** Logs IntelliJ du Gateway
- **MS3:** Logs IntelliJ de forecast-service
- **Keycloak:** `docker logs skycast-keycloak`

---

**Auteur:** SkyCast Team  
**Date:** 26 décembre 2026  
**Version Frontend:** Angular 22.3.0
