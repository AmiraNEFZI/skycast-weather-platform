# 🐘 Installation PostgreSQL pour MS1 (Location Service)

## Option 1: Installation Windows (Recommandé)

### Étape 1: Télécharger PostgreSQL
1. Aller sur: https://www.postgresql.org/download/windows/
2. Télécharger **PostgreSQL 16** (Windows x86-64)
3. Lancer l'installateur

### Étape 2: Installation
1. **Composants à installer:**
   - ✅ PostgreSQL Server
   - ✅ pgAdmin 4
   - ✅ Command Line Tools
   - ❌ Stack Builder (optionnel)

2. **Port:** Laisser **5432** (par défaut)

3. **Mot de passe:**
   - Utilisateur: `postgres`
   - Mot de passe: `postgres` (ou votre choix)
   - ⚠️ **Notez-le!**

4. **Locale:** Laisser par défaut

5. Cliquez sur **Next** puis **Install**

### Étape 3: Créer la base de données

#### Via pgAdmin 4:
1. Ouvrir **pgAdmin 4**
2. Se connecter avec le mot de passe
3. Clic droit sur **Databases** → **Create** → **Database**
4. Nom: `skycast_location`
5. Owner: `postgres`
6. Cliquez sur **Save**

#### Via CMD:
```cmd
# Se connecter à PostgreSQL
psql -U postgres

# Créer la base de données
CREATE DATABASE skycast_location;

# Vérifier
\l

# Quitter
\q
```

### Étape 4: Vérifier l'installation
```cmd
psql -U postgres -d skycast_location -c "SELECT version();"
```

Vous devriez voir: `PostgreSQL 16.x`

---

## Option 2: Utiliser Docker (Plus Simple)

```cmd
# Démarrer PostgreSQL avec Docker
docker run -d ^
  --name postgres-skycast ^
  -p 5432:5432 ^
  -e POSTGRES_USER=postgres ^
  -e POSTGRES_PASSWORD=postgres ^
  -e POSTGRES_DB=skycast_location ^
  -v postgres-data:/var/lib/postgresql/data ^
  postgres:16-alpine

# Vérifier
docker ps | findstr postgres

# Se connecter
docker exec -it postgres-skycast psql -U postgres -d skycast_location
```

---

## ✅ Configuration Location Service

Le service utilise déjà les bonnes variables d'environnement:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/skycast_location
spring.datasource.username=postgres
spring.datasource.password=postgres
```

Flyway va automatiquement créer les tables au démarrage! 🎉

---

## 🧪 Test

```cmd
# Lancer location-service (IntelliJ ou Maven)
cd Backend/location-service
mvn spring-boot:run

# Vérifier les tables créées
psql -U postgres -d skycast_location -c "\dt"
```

Vous devriez voir:
- `cities`
- `countries`
- `timezones`
- `flyway_schema_history`
