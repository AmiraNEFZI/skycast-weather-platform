# 🎨 Interfaces SkyCast - Guide Rapide

## 🚀 URLs Principales

### 🔐 Authentification
- **Page de connexion:** http://localhost:4200/login
- **Comptes de test:**
  - 👨‍💼 Admin: `admin@skycast.tn` / `admin123`
  - 👤 User: `user@skycast.tn` / `user123`

### 📊 Dashboard Admin (MS3)
- **URL:** http://localhost:4200/administration/dashboard
- **Statistiques en temps réel**
- **Actions rapides** (sync, cleanup, export)
- **Vue d'ensemble** des prévisions

### 🌍 Administration Générale
- **Catalogue:** http://localhost:4200/administration/catalogue
- **Prévisions (CRUD):** http://localhost:4200/administration/previsions
- **Météo:** http://localhost:4200/administration/meteo
- **Air et UV:** http://localhost:4200/administration/air-et-uv
- **Irrigation:** http://localhost:4200/administration/irrigation
- **Comptes:** http://localhost:4200/administration/comptes

## 🎯 Fonctionnalités par Interface

### 1. Page de Connexion/Inscription
✨ **Nouvelles fonctionnalités:**
- Design moderne avec animations météo
- Onglets Connexion/Inscription
- Validation en temps réel
- Boutons de connexion rapide pour les tests
- Messages d'erreur clairs
- Animation du soleil et des nuages

### 2. Dashboard Admin MS3
✨ **Votre dashboard personnalisé:**
- 📊 **4 cartes statistiques:**
  - Prévisions totales
  - Villes synchronisées
  - Synchronisations du jour
  - Taux de succès
- 📈 **Graphique par ville:**
  - Nombre de prévisions par ville
  - Barre de progression visuelle
- ⚡ **Synchros récentes:**
  - Liste des dernières synchronisations
  - Statut succès/échec
  - Horodatage
- 🔧 **Actions rapides:**
  - Synchroniser toutes les villes
  - Nettoyer anciennes prévisions
  - Exporter les données
  - Voir les logs
- ⚙️ **Configuration:**
  - Info du service (port 8033)
  - Base de données (MongoDB)
  - Version API

### 3. Page Admin Prévisions (CRUD)
✅ **Fonctionnalités complètes:**
- **Configurations de synchronisation:**
  - Créer/Modifier/Supprimer des configs
  - Définir la fréquence (1-24h)
  - Définir l'horizon (1-7 jours)
  - Activer/Désactiver par ville
  - Forcer une synchro manuelle
- **Prévisions horaires:**
  - Afficher toutes les prévisions
  - Filtrer par ville
  - Créer/Modifier/Supprimer
  - Voir la source (OPEN_METEO/MANUELLE)
- **Prévisions quotidiennes:**
  - 7 jours de prévisions
  - Températures min/max
  - Conditions météo
  - CRUD complet
- **Purge des données:**
  - Supprimer toutes les prévisions d'une ville

## 🔑 Niveaux d'Accès

### 👤 Utilisateur Normal (ROLE_USER)
- ✅ Consulter les prévisions publiques
- ✅ Gérer ses activités planifiées
- ✅ Consulter ses favoris
- ✅ Recevoir des alertes
- ❌ Pas d'accès administration

### 👨‍💼 Administrateur (ROLE_ADMIN)
- ✅ Toutes les fonctions utilisateur
- ✅ Dashboard admin MS3
- ✅ CRUD prévisions
- ✅ CRUD configurations sync
- ✅ Gestion du catalogue de villes
- ✅ Accès à tous les microservices
- ✅ Actions de maintenance

## 🎨 Design

### Palette de Couleurs
- **Principal:** `#667eea` (violet)
- **Secondaire:** `#764ba2` (violet foncé)
- **Succès:** `#10b981` (vert)
- **Avertissement:** `#f59e0b` (orange)
- **Erreur:** `#ef4444` (rouge)
- **Info:** `#06b6d4` (cyan)

### Composants Modernes
- 🎯 Cartes avec ombre et hover
- 📊 Graphiques animés
- 🔄 Spinners de chargement
- ✨ Transitions fluides
- 📱 Design responsive
- 🌈 Gradients attractifs

## 🔧 Configuration Keycloak

### Initialiser Keycloak (si nécessaire)
```bash
# Sur Linux/Mac
bash keycloak-init.sh

# Sur Windows (PowerShell)
# Utilisez le Keycloak Admin Console
# http://localhost:8080
# Username: admin
# Password: admin
```

### Créer un Utilisateur Manuellement
1. Aller sur http://localhost:8080
2. Se connecter (admin/admin)
3. Sélectionner le realm **SkyCast**
4. Aller dans **Users** → **Add user**
5. Remplir les informations
6. Aller dans **Credentials** → Définir le mot de passe
7. Aller dans **Role Mappings** → Assigner **ROLE_USER** ou **ROLE_ADMIN**

## 📱 Pages Publiques (Sans Auth)

- 🏠 **Dashboard:** http://localhost:4200
- 🗺️ **Cartes:** http://localhost:4200/cartes
- ☀️ **Prévisions:** http://localhost:4200/previsions
- 🌫️ **Air et UV:** http://localhost:4200/air-et-uv
- 💧 **Irrigation:** http://localhost:4200/irrigation
- 🧪 **Démo:** http://localhost:4200/demonstration

## 📱 Pages Privées (Auth Requise)

- ⭐ **Favoris:** http://localhost:4200/favoris
- 🔔 **Alertes:** http://localhost:4200/alertes
- 👨‍💼 **Administration:** http://localhost:4200/administration

## 🧪 Tests Rapides

### Test Login
```bash
# Ouvrir la page de connexion
http://localhost:4200/login

# Cliquer sur "Admin (admin@skycast.tn)"
# Ou remplir manuellement
```

### Test Dashboard Admin
```bash
# Se connecter en tant qu'admin
# Aller sur: http://localhost:4200/administration/dashboard
# Vérifier les statistiques
# Cliquer sur "Actualiser"
```

### Test CRUD Prévisions
```bash
# Aller sur: http://localhost:4200/administration/previsions
# Sélectionner une ville
# Cliquer sur "Saisir une prévision"
# Remplir et soumettre
```

## 🎉 Ce qui est Prêt

✅ Page de connexion/inscription moderne  
✅ Dashboard admin personnalisé pour MS3  
✅ CRUD complet des prévisions  
✅ CRUD des configurations de synchronisation  
✅ Interface admin séparée des utilisateurs  
✅ Design moderne et responsive  
✅ Animations fluides  
✅ Gestion des erreurs  
✅ Support Keycloak intégré  

## 🚀 Prochaines Étapes

Pour avoir une authentification 100% fonctionnelle:
1. ✅ Keycloak est configuré
2. ✅ Les roles existent (ROLE_USER, ROLE_ADMIN)
3. ✅ Les comptes de test sont créés
4. 🔄 Intégrer `keycloak-js` dans le frontend
5. 🔄 Implémenter les guards Angular avec les rôles
6. 🔄 Ajouter l'interceptor pour le token JWT

**Note:** Actuellement en mode `keycloak` mais avec auth mockée pour tester l'interface. Pour activer la vraie auth Keycloak, il faut implémenter l'intégration keycloak-js.
