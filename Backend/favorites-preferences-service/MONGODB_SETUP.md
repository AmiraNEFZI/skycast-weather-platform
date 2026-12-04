# MongoDB Setup pour Favorites-Preferences Service

## 📋 Configuration

### 1️⃣ Base de données : `skycast_favorites`
La base de données sera créée automatiquement par Spring Boot au démarrage.

### 2️⃣ Collections créées automatiquement

L'application crée automatiquement 2 collections avec les indexes :

#### Collection : `favorites`
```json
{
  "_id": ObjectId("..."),
  "userId": "user123",
  "cityId": 1,
  "cityName": "Paris",
  "country": "France",
  "alias": "Home",
  "position": 1,
  "isDefault": true,
  "createdAt": ISODate("2024-01-15T10:30:00Z")
}
```

**Indexes créés automatiquement :**
- userId (single index)
- userId + position (compound index)
- userId + cityId (unique index)
- userId + isDefault (compound index)
- createdAt (descending)

#### Collection : `user_preferences`
```json
{
  "_id": "user123",  // userId is the _id
  "temperatureUnit": "celsius",
  "windSpeedUnit": "kmh",
  "language": "fr",
  "theme": "light",
  "notificationsEnabled": true,
  "defaultCityId": 1,
  "updatedAt": ISODate("2024-01-15T10:30:00Z")
}
```

**Indexes créés automatiquement :**
- updatedAt (descending)

---

## 🚀 Démarrage de l'application

### Prérequis
- MongoDB lancé sur `localhost:27017`
- Credentials : `root / root`

### Lancer l'application
```bash
mvn spring-boot:run
```

Ou depuis l'IDE (Run → Run FavoritesPreferencesApplication)

### Vérification dans MongoDB Compass

1. Ouvrez MongoDB Compass
2. Connectez-vous à : `mongodb://root:root@localhost:27017`
3. Sélectionnez la base : `skycast_favorites`
4. Vous verrez les 2 collections avec les indexes ✅

---

## 🔧 Utilisation des APIs

### Créer un favori
```bash
POST /api/favorites
{
  "userId": "user123",
  "cityId": 1,
  "cityName": "Paris",
  "country": "France",
  "alias": "Home",
  "position": 1,
  "isDefault": true
}
```

### Récupérer les favoris d'un utilisateur
```bash
GET /api/favorites/user123
```

### Créer/Mettre à jour les préférences
```bash
POST /api/preferences
{
  "userId": "user123",
  "temperatureUnit": "celsius",
  "windSpeedUnit": "kmh",
  "language": "fr",
  "theme": "light",
  "notificationsEnabled": true,
  "defaultCityId": 1
}
```

---

## 📝 Notes importantes

- ✅ Les collections sont créées automatiquement au premier démarrage
- ✅ Les indexes sont créés automatiquement
- ✅ Pas besoin d'exécuter de script SQL
- ✅ MongoDB crée la base de données automatiquement
- ⚠️ Ne supprimez pas les collections manuellement (elles seront recréées)

---

## ❌ Troubleshooting

### Erreur : "Connection refused"
- Vérifiez que MongoDB est lancé sur localhost:27017
- Vérifiez les credentials : root / root

### Collections vides
- Lancez l'application une première fois
- Les collections seront créées au startup

### Les indexes ne s'affichent pas
- Attendez quelques secondes après le démarrage
- Rafraîchissez MongoDB Compass (F5)

