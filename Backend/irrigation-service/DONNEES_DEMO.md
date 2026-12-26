# Données de démonstration – MS2 (irrigation-service)

## 📋 Vue d'ensemble

Au démarrage de **MS2**, un seeder Java (`DemoDataInitializer`) crée automatiquement des données de démonstration dans la base de données `skycast_irrigation`. Ces données permettent de tester l'application immédiatement, sans saisie manuelle.

## ✅ Données créées

### 4 parcelles de démonstration
- `[DEMO] Tomates – Tunis` (2,5 ha, irrigation goutte-à-goutte)
- `[DEMO] Pommes de terre – Sousse` (1,8 ha, aspersion)
- `[DEMO] Maïs – Sfax` (4 ha, gravitaire)
- `[DEMO] Blé – Monastir` (3 ha, aspersion)

Chaque parcelle possède :
- 3 irrigations historiques (il y a 8, 5 et 2 jours)
- Des coordonnées GPS et un ID de ville MS1
- Un propriétaire par défaut : `demo-farmer`

### 2 restrictions
- `[DEMO] Restriction préventive – Tunis` (active : aujourd'hui → +3 jours)
- `[DEMO] Ancienne restriction – Sousse` (terminée : il y a 20 jours → il y a 15 jours)

## 🔧 Configuration (application.properties)

```properties
# Activation/désactivation du seeder
irrigation.seed.enabled=${IRRIGATION_SEED_ENABLED:true}

# Propriétaire par défaut des parcelles de démo
irrigation.seed.owner-id=${IRRIGATION_SEED_OWNER_ID:demo-farmer}
irrigation.seed.owner-name=${IRRIGATION_SEED_OWNER_NAME:Agriculteur démo}

# IDs des villes MS1 (Tunis, Sousse, Sfax, Monastir)
irrigation.seed.city-ids=${IRRIGATION_SEED_CITY_IDS:1,2,3,4}

# Calcul automatique des bilans (désactivé par défaut)
irrigation.seed.compute-bilans=false
```

### Variables d'environnement

Ces propriétés peuvent être surchargées via des variables d'environnement :

| Variable | Défaut | Description |
|----------|--------|-------------|
| `IRRIGATION_SEED_ENABLED` | `true` | Active/désactive le seeder |
| `IRRIGATION_SEED_OWNER_ID` | `demo-farmer` | ID Keycloak (`sub`) du propriétaire |
| `IRRIGATION_SEED_OWNER_NAME` | `Agriculteur démo` | Nom affiché du propriétaire |
| `IRRIGATION_SEED_CITY_IDS` | `1,2,3,4` | IDs des villes MS1 (séparés par virgule) |

## 👤 Rattacher les parcelles de démo à votre compte

Par défaut, les parcelles de démo appartiennent à `demo-farmer`. **Un agriculteur ne voit que les parcelles dont le `userId` correspond à son `sub` Keycloak.**

### Pour voir les parcelles de démo dans votre compte :

1. **Ouvrir la console Keycloak** : [http://localhost:8080/admin](http://localhost:8080/admin)
2. **Realm** → `SkyCast` → **Users**
3. Cliquer sur votre utilisateur (ex: `farmer1`)
4. Copier la valeur du champ **ID** (ex: `a1b2c3d4-e5f6-7890-abcd-ef1234567890`)
5. **Ajouter la variable d'environnement** dans la configuration de lancement de MS2 :
   ```
   IRRIGATION_SEED_OWNER_ID=a1b2c3d4-e5f6-7890-abcd-ef1234567890
   ```
6. **Relancer MS2** : le seeder détectera les parcelles `[DEMO]` et mettra à jour leur propriétaire

> **Note** : Un administrateur voit toutes les parcelles, quel que soit le propriétaire.

## 🛡️ Idempotence et sécurité

- **Marqueur `[DEMO]`** : Toutes les données créées par le seeder portent ce préfixe dans leur nom/motif
- **Pas de doublons** : Relancer MS2 plusieurs fois ne crée pas de nouvelles données
- **Données préservées** : Le seeder ne modifie ni ne supprime jamais vos données existantes
- **Résilient** : En cas d'erreur, un simple warning est loggé, MS2 démarre normalement
- **Pas d'événements RabbitMQ** : Le seeder écrit directement via les repositories

## 🚫 Désactiver le seeder

### Option 1 : Variable d'environnement
Ajouter dans la configuration de lancement de MS2 :
```
IRRIGATION_SEED_ENABLED=false
```

### Option 2 : Modifier application.properties
```properties
irrigation.seed.enabled=false
```

## 🗑️ Supprimer les données de démo

Pour supprimer les données de démo de votre base :

```sql
-- Irrigations des parcelles démo
DELETE FROM irrigation WHERE parcelle_id IN (
    SELECT id FROM parcelle WHERE nom LIKE '[DEMO]%'
);

-- Bilans des parcelles démo
DELETE FROM bilan_hydrique WHERE parcelle_id IN (
    SELECT id FROM parcelle WHERE nom LIKE '[DEMO]%'
);

-- Parcelles démo
DELETE FROM parcelle WHERE nom LIKE '[DEMO]%';

-- Restrictions démo
DELETE FROM restriction_irrigation WHERE motif LIKE '[DEMO]%';
```

Ensuite, relancer MS2 avec `IRRIGATION_SEED_ENABLED=false` pour éviter leur recréation.

## 📌 Notes techniques

- **Ordre d'exécution** : Le seeder s'exécute après `DataInitializer` (cultures) grâce à `@Order(2)`
- **Dépendances** : Les cultures (Tomate, Pomme de terre, Maïs, Blé) doivent exister avant le seeder
- **Tests** : Le test de contexte désactive automatiquement le seeder (`irrigation.seed.enabled=false`)
- **IDs des villes** : Si vos IDs MS1 diffèrent, ajustez `IRRIGATION_SEED_CITY_IDS` (ex: `10,20,30,40`)

## 🤝 Partage avec vos camarades

Vos camarades n'ont **rien à faire de spécial** :
1. Cloner le projet
2. Lancer MS2
3. Les données de démo apparaissent automatiquement

S'ils veulent les rattacher à leur compte, ils suivent la procédure de rattachement ci-dessus.
