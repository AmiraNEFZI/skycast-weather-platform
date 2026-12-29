# 🐰 RabbitMQ — Événements MS2 Irrigation Service

## 📡 Exchange commun

**Nom** : `skycast.events`  
**Type** : Topic  
**Durable** : Oui  
**Auto-delete** : Non

Tous les microservices SkyCast utilisent cet exchange unique. Chaque service déclare **ses propres queues** (jamais partagées).

---

## 📤 Événements PUBLIÉS par MS2

MS2 publie 5 routing keys d'événements métier en **JSON** (`application/json`, UTF-8) :

### 1️⃣ `irrigation.bilan.computed` — Bilan hydrique calculé

**Quand** : Après calcul d'un bilan quotidien (météo OpenMeteo + Kc culture + irrigations).

**Payload** :
```json
{
  "parcelleId": 123,
  "userId": "auth0|abc123",
  "villeId": "tunis",
  "culture": "Tomate",
  "date": "2024-12-15",
  "et0Mm": 5.2,
  "pluieMm": 2.1,
  "etcMm": 4.8,
  "irrigationMm": 10.0,
  "reserveMm": 25.5,
  "tauxRemplissage": 85,
  "occurredAt": "2024-12-15T14:32:10.456Z"
}
```

**Champs** :
- `parcelleId` (number) : ID de la parcelle
- `userId` (string) : Propriétaire (sub Keycloak)
- `villeId` (string) : Ville de la parcelle
- `culture` (string) : Nom de la culture
- `date` (string ISO) : Date du bilan
- `et0Mm` (number) : Évapotranspiration de référence (mm)
- `pluieMm` (number) : Pluie du jour (mm)
- `etcMm` (number) : Évapotranspiration de la culture (mm)
- `irrigationMm` (number) : Volume irrigué déclaré (mm)
- `reserveMm` (number) : Réserve hydrique fin de journée (mm)
- `tauxRemplissage` (number) : Taux de remplissage de la réserve (%)
- `occurredAt` (string ISO) : Timestamp de l'événement

**Consommateurs potentiels** : MS7 Analytics, MS5 Notifications (alerte tendance).

---

### 2️⃣ `irrigation.reserve.low` — Alerte réserve basse

**Quand** : Lorsqu'un bilan calculé montre que `reserveMm < seuilMm` (parcelle en stress hydrique).

**Payload** :
```json
{
  "userId": "auth0|def456",
  "parcelleId": 55,
  "nomParcelle": "Parcelle Nord",
  "reserveMm": 12.3,
  "seuilMm": 15.0,
  "tauxRemplissage": 82,
  "date": "2024-12-20",
  "occurredAt": "2024-12-20T08:15:42.789Z"
}
```

**Champs** :
- `userId` (string) : Propriétaire à notifier
- `parcelleId` (number) : ID de la parcelle concernée
- `nomParcelle` (string) : Nom de la parcelle
- `reserveMm` (number) : Réserve actuelle (mm)
- `seuilMm` (number) : Seuil critique (mm)
- `tauxRemplissage` (number) : Taux de remplissage (%)
- `date` (string ISO) : Date du bilan
- `occurredAt` (string ISO) : Timestamp de l'événement

**Consommateurs potentiels** : MS5 Notifications (email/push agriculteur).

---

### 3️⃣ `irrigation.restriction.published` — Restriction d'eau publiée

**Quand** : Un admin crée/active une restriction d'eau pour une ville (sécheresse, maintenance réseau).

**Payload** :
```json
{
  "restrictionId": 42,
  "villeId": "6",
  "villeNom": "Sfax",
  "dateDebut": "2024-12-01",
  "dateFin": "2024-12-31",
  "motif": "Sécheresse \"extrême\" en cours",
  "userIds": ["user1", "user2"],
  "occurredAt": "2024-11-28T10:00:00.000Z"
}
```

**Champs** :
- `restrictionId` (number) : ID de la restriction
- `villeId` (string) : `cities.id` de MS1 en texte (ex. `"6"` ; anciens slugs tolérés en secours)
- `villeNom` (string) : Nom de la ville (informatif, ajouté pour MS5 / MS1)
- `dateDebut` (string ISO) : Date de début
- `dateFin` (string ISO) : Date de fin
- `motif` (string) : Raison de la restriction (peut contenir guillemets/sauts de ligne)
- `userIds` (array string) : Liste des agriculteurs concernés (parcelles dans cette ville)
- `occurredAt` (string ISO) : Timestamp de l'événement

**Consommateurs** : MS5 Notifications (alerte agriculteurs), **MS1** (projection
`location.restrictions.published`), MS7 Analytics.

---

### 4️⃣ `irrigation.restriction.updated` — Restriction d'eau modifiée

**Quand** : Un admin modifie les dates ou le motif d'une restriction existante. Routing key distinct
de `published` pour éviter que MS5 ne renvoie une notification en double ; MS1 rafraîchit sa
projection.

**Payload** : identique à `irrigation.restriction.published`, **sans `userIds`**, avec un
`occurredAt` mis à jour.

**Consommateur** : **MS1** (`location.restrictions.updated`).

---

### 5️⃣ `irrigation.restriction.deleted` — Restriction d'eau supprimée

**Quand** : Un admin supprime une restriction d'eau.

**Payload** :
```json
{
  "restrictionId": 42,
  "villeId": "6",
  "occurredAt": "2024-12-28T10:00:00.000Z"
}
```

**Consommateur** : **MS1** (`location.restrictions.deleted`) : marque la restriction comme
supprimée ou enregistre un tombeau si la création n'a jamais été reçue, afin d'empêcher un rejeu
tardif de `published`/`updated` de la ressusciter. L'idempotence et l'ordre sont assurés par
`restrictionId` + `occurredAt` côté MS1.

---

## 📥 Événements CONSOMMÉS par MS2

### `location.deleted` — Ville supprimée (depuis MS1)

**Routing key** : `location.deleted`  
**Queue MS2** : `irrigation.location.deleted.queue` (durable, dédiée à MS2)

**Format accepté** :

#### **1. JSON (prioritaire, depuis MS1 d'Ahmed)** :
```json
{
  "cityId": 12,
  "villeId": "sfax",
  "cityName": "Sfax",
  "occurredAt": "2024-12-19T16:00:00Z"
}
```

MS2 extrait l'identifiant de ville :
- Priorité 1 : champ `villeId` (string) s'il est non vide
- Priorité 2 : champ `cityId` (converti en string)

#### **2. Texte brut (compatibilité tests manuels)** :
```
sfax
```
ou avec guillemets :
```
"sfax"
```

**Comportement** :
- Identifiant extrait → Appel `ParcelleService.terminerParVille(villeId)`
- Toutes les parcelles de cette ville passent à `statut = TERMINEE`
- JSON invalide ou identifiant vide → Log warning, **pas de requeue** (config `default-requeue-rejected=false`)
- Idempotent : rejouer le même message → 0 parcelle terminée (déjà fait)

---

## 🛠️ Queues MS2

| Nom de la queue | Routing key | Durable | Arguments |
|-----------------|-------------|---------|-----------|
| `irrigation.location.deleted.queue` | `location.deleted` | Oui | — |
| `irrigation.test.queue` | `irrigation.#` | Oui | TTL 1h, max-length 100 |

**Note** : `irrigation.test.queue` est une queue observateur (dev/debug) qui capture tous les événements publiés par MS2 (`irrigation.*`).

---

## 🧪 Test manuel via RabbitMQ Management UI

### 1. Publier un événement `location.deleted` (simuler MS1)

1. Ouvre http://localhost:15672 (guest / guest)
2. Va dans **Exchanges** → `skycast.events`
3. Section **Publish message** :
   - **Routing key** : `location.deleted`
   - **Headers** : `content_type` = `application/json`
   - **Payload** :
     ```json
     {"cityId":4,"villeId":"sfax","cityName":"Sfax","occurredAt":"2024-12-19T16:00:00Z"}
     ```
4. Clique **Publish message**
5. Vérifie les logs MS2 : `Ville supprimée reçue : sfax => X parcelle(s) terminée(s)`

### 2. Vérifier les événements publiés par MS2

1. Va dans **Queues** → `irrigation.test.queue`
2. Section **Get messages** → **Get Message(s)**
3. Tu verras les événements `irrigation.bilan.computed`, `irrigation.reserve.low`, etc.

---

## 📋 Configuration Spring (application.properties)

```properties
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest
spring.rabbitmq.listener.simple.default-requeue-rejected=false
```

**Important** : `default-requeue-rejected=false` évite les boucles infinies en cas de message invalide (rejeté directement, pas renvoyé dans la queue).

---

## 🔗 Contrat commun SkyCast

- **Exchange unique** : `skycast.events` (durable, non auto-delete)
- **Format** : JSON (`application/json`, UTF-8)
- **Chaque service déclare ses propres queues** (jamais partagées)
- **Routing keys** : `<service>.<ressource>.<action>` (ex : `irrigation.bilan.computed`)
- **Champ `occurredAt`** : Obligatoire (ISO-8601, timestamp de l'événement)

---

## 📞 Contact

Propriétaire MS2 : Amira  
Package : `tn.esprit.irrigation`  
Port : 9082
