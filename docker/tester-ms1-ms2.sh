#!/bin/bash
# Test de bout en bout de MS1 + MS2 dans Docker (utilisateurs crees par creer-utilisateurs-test.sh).
# Phase 1 : docker compose --profile amira up -d --build
MS1=http://localhost:8081
MS2=http://localhost:9082
GW=http://localhost:8085
KC_PORT="${KEYCLOAK_HTTP_PORT:-}"
if [ -z "$KC_PORT" ] && [ -f .env ]; then
  KC_PORT=$(sed -n 's/\r$//; s/^KEYCLOAK_HTTP_PORT=//p' .env | tail -1)
fi
KC="http://localhost:${KC_PORT:-8080}"
KO=0

token() { curl -s -m 60 "$KC/realms/SkyCast/protocol/openid-connect/token" \
  -d grant_type=password -d client_id=skycast-postman -d "username=$1" -d "password=$1" \
  | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p'; }

t() { # description, code attendu, arguments curl
  local d="$1" a="$2"; shift 2
  local c; c=$(curl -s -m 20 -o /tmp/rep.json -w '%{http_code}' "$@")
  if [ "$c" = "$a" ]; then echo "OK  $d ($c)"; else echo "KO  $d : $c au lieu de $a"; head -c 300 /tmp/rep.json; echo; KO=1; fi
}

U=$(token user1); A=$(token admin1)
[ -n "$U" ] && [ -n "$A" ] && echo "OK  tokens Keycloak recus" || { echo "KO  pas de token"; exit 1; }
HU="Authorization: Bearer $U"; HA="Authorization: Bearer $A"; J="Content-Type: application/json"

# --- Sante et lecture publique ---
t "sante MS1"                              200 "$MS1/cities/nearby?latitude=36.8&longitude=10.2"
t "sante MS2"                              200 $MS2/api/irrigation/instance
t "MS1 ville publique via Gateway"         200 $GW/cities/1
t "MS2 cultures sans token"                200 $MS2/api/irrigation/cultures
grep -q '"nom":"Tomate"' /tmp/rep.json && echo "OK  catalogue MS2 initialise" || { echo "KO  cultures non initialisees"; KO=1; }
t "Gateway -> MS2 cultures"                200 $GW/api/irrigation/cultures
t "MS2 parcelles sans token refusees"      401 $MS2/api/irrigation/parcelles
t "MS2 parcelles avec token user"          200 -H "$HU" $MS2/api/irrigation/parcelles

# --- Communication synchrone MS1 -> MS2 (OpenFeign + Eureka + token forwarde) ---
MOTIF="Test Docker MS1-MS2 $(date +%s)"
t "MS2 creation restriction (admin)"       201 -H "$HA" -H "$J" \
  -d "{\"villeId\":\"1\",\"dateDebut\":\"2020-01-01\",\"dateFin\":\"2099-12-31\",\"motif\":\"$MOTIF\"}" \
  $MS2/api/irrigation/restrictions
RID=$(sed -n 's/^{"id":\([0-9]*\).*/\1/p' /tmp/rep.json)
t "MS1 -> MS2 restrictions sans token"     401 $MS1/cities/1/restrictions
t "MS1 -> MS2 restrictions synchrones"     200 -H "$HU" $MS1/cities/1/restrictions
grep -q "$MOTIF" /tmp/rep.json && echo "OK  restriction visible depuis MS1" || { echo "KO  restriction absente de la reponse MS1"; head -c 300 /tmp/rep.json; echo; KO=1; }
t "Gateway -> MS1 -> MS2 restrictions"     200 -H "$HU" $GW/cities/1/restrictions
grep -q "$MOTIF" /tmp/rep.json && echo "OK  restriction visible via Gateway" || { echo "KO  restriction absente via Gateway"; KO=1; }
[ -n "$RID" ] && curl -s -m 20 -X DELETE -H "$HA" $MS2/api/irrigation/restrictions/$RID >/dev/null

# --- Communication asynchrone MS1 -> MS2 (RabbitMQ location.deleted en JSON) ---
t "MS1 creation ville de test"             201 -H "$HA" -H "$J" \
  -d "{\"name\":\"Ville Test MS2 $(date +%s)\",\"latitude\":34.1,\"longitude\":9.1,\"countryId\":1,\"timezoneId\":1}" \
  $MS1/admin/cities
V=$(sed -n 's/^{"id":\([0-9]*\).*/\1/p' /tmp/rep.json)
[ -n "$V" ] || { echo "KO  ville de test non creee"; exit 1; }
# MS1 publie villeId = String.valueOf(cityId) dans location.deleted
t "MS2 creation parcelle ACTIVE"           201 -H "$HU" -H "$J" \
  -d "{\"nom\":\"Parcelle Test Docker\",\"villeId\":\"$V\",\"latitude\":34.1,\"longitude\":9.1,\"cultureId\":1,\"surfaceHa\":1.0,\"dateSemis\":\"2026-01-01\",\"typeSol\":\"LIMONEUX\",\"modeIrrigation\":\"GOUTTE\",\"debitPompeM3h\":10.0}" \
  $MS2/api/irrigation/parcelles
PID=$(sed -n 's/^{"id":\([0-9]*\).*/\1/p' /tmp/rep.json)
[ -n "$PID" ] || { echo "KO  parcelle de test non creee"; exit 1; }
grep -q '"statut":"ACTIVE"' /tmp/rep.json && echo "OK  parcelle initialement ACTIVE" || { echo "KO  parcelle non ACTIVE"; KO=1; }
t "MS1 suppression de la ville"            204 -X DELETE -H "$HA" $MS1/admin/cities/$V
sleep 4
t "MS2 relecture parcelle apres event"     200 -H "$HU" $MS2/api/irrigation/parcelles/$PID
grep -q '"statut":"TERMINEE"' /tmp/rep.json && echo "OK  parcelle terminee par location.deleted" || { echo "KO  evenement location.deleted non traite par MS2"; head -c 300 /tmp/rep.json; echo; KO=1; }

exit $KO
