# SkyCast - Docker Compose

Tout tourne dans des conteneurs : MS1, MS2, MS4, PostgreSQL (MS1), MySQL (MS2), MongoDB (MS4), RabbitMQ, Keycloak, Eureka, Gateway et Frontend.

## 1. Preparation

Copier le modele et remplacer les mots de passe (lettres/chiffres uniquement, pas de `@ : / $`) :

```bash
cp .env.example .env
```

Si le port `8080` est deja pris sur votre machine (par exemple par Oracle XE), mettre dans `.env` :

```bash
KEYCLOAK_HTTP_PORT=8180
```

Les service, la Gateway, le Frontend et les scripts de test lisent cette valeur.

## 2. Phase 1 : Ahmed (MS1) + Amira (MS2)

```bash
docker compose --profile amira up -d --build
```

Conteneurs lances : `postgres`, `mysql`, `rabbitmq`, `keycloak`, `eureka-server`, `ms1-location`, `ms2-irrigation`, `api-gateway`, `frontend`.

Creer les utilisateurs de test Keycloak (une seule fois, ils restent dans le volume) :

```bash
docker compose exec keycloak bash /opt/keycloak/creer-utilisateurs-test.sh
```

Tester MS1 + MS2 (health, securite Keycloak, MS1 -> MS2 synchrone, MS1 -> MS2 asynchrone `location.deleted`) :

```bash
bash docker/tester-ms1-ms2.sh
```

## 3. Phase 2 : Ahmed (MS1) + Yassmin (MS4)

Fermer Amira (MS2 + MySQL) :

```bash
docker compose --profile amira down
```

Puis lancer Yassmin (MS1 + MS4 + MongoDB) :

```bash
docker compose --profile yassmin up -d --build
```

Tester MS1 + MS4 (favoris, preferences, Gateway, Feign MS4 -> MS1, RabbitMQ `location.deleted`) :

```bash
bash docker/tester-ms4.sh
```

Les volumes (`postgres-data`, `mysql-data`, `mongo-data`, `keycloak-data`) sont conserves entre les phases. Pour repartir de zero :

```bash
docker compose --profile amira --profile yassmin down -v
```

## 4. Tout lancer en meme temps

```bash
docker compose --profile amira --profile yassmin up -d --build
```

## URLs utiles

| Service | URL |
| --- | --- |
| Frontend | http://localhost:4200 |
| Keycloak | http://localhost:8080 (ou `KEYCLOAK_HTTP_PORT`) |
| Gateway | http://localhost:8085 |
| MS1 | http://localhost:8081 |
| MS2 | http://localhost:9082 |
| MS4 | http://localhost:8084/api |
| Eureka | http://localhost:8761 |
| RabbitMQ management | http://localhost:15673 (`RABBITMQ_DEFAULT_USER` / `RABBITMQ_DEFAULT_PASS`) |
