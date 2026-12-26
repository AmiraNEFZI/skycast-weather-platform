#!/bin/bash
# Test de bout en bout de MS4 dans Docker (utilisateurs crees par creer-utilisateurs-test.sh).
MS4=http://localhost:8084/api
GW=http://localhost:8085/favorites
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

t "sante MS4"                              200 $MS4/health
t "favoris sans token refuses"             401 $MS4/users/me/favorites
t "liste des favoris"                      200 -H "$HU" $MS4/users/me/favorites
# On repart sans le favori de test d'un lancement precedent
OLD=$(sed -n 's/.*"id":"\([^"]*\)"[^}]*"cityId":1[,}].*/\1/p' /tmp/rep.json)
[ -n "$OLD" ] && curl -s -m 20 -X DELETE -H "$HU" $MS4/users/me/favorites/$OLD
t "MS4 -> MS1 : ville 1"                   200 -H "$HU" $MS4/users/me/favorites/city/1
t "ajout du favori Tunis"                  201 -H "$HU" -H "$J" -d '{"cityId":1,"position":1}' $MS4/users/me/favorites
cat /tmp/rep.json; echo
ID=$(sed -n 's/.*"id":"\([^"]*\)".*/\1/p' /tmp/rep.json)
t "doublon refuse"                         409 -H "$HU" -H "$J" -d '{"cityId":1,"position":1}' $MS4/users/me/favorites
t "ville inconnue refusee par MS1"         404 -H "$HU" -H "$J" -d '{"cityId":9999,"position":1}' $MS4/users/me/favorites
t "route admin interdite a user1"          403 -H "$HU" $MS4/admin/favorites
t "route admin permise a admin1"           200 -H "$HA" $MS4/admin/favorites
t "Gateway sans token refusee"             401 $GW/users/me/favorites
t "Gateway -> MS4 : favoris"               200 -H "$HU" $GW/users/me/favorites
t "Gateway -> MS4 : preferences"           200 -H "$HU" $GW/users/me/preferences
t "suppression du favori"                  204 -X DELETE -H "$HU" $MS4/users/me/favorites/$ID

# --- RabbitMQ : MS1 supprime une ville -> MS4 nettoie (ville creee pour le test, jamais une ville du seed) ---
MS1=http://localhost:8081
t "MS1 : creation d'une ville de test"     201 -H "$HA" -H "$J" -d "{\"name\":\"Ville Test MS4 $(date +%s)\",\"latitude\":33.1,\"longitude\":8.3,\"countryId\":1,\"timezoneId\":1}" $MS1/admin/cities
V=$(sed -n 's/^{"id":\([0-9]*\).*/\1/p' /tmp/rep.json)
[ -n "$V" ] || { echo "KO  ville de test non creee"; exit 1; }
t "ajout de la ville de test en favori"    201 -H "$HU" -H "$J" -d "{\"cityId\":$V,\"position\":1}" $MS4/users/me/favorites
# Seule la route admin permet de choisir la ville par defaut ; l id utilisateur vient du favori cree
USERID=$(sed -n 's/.*"userId":"\([^"]*\)".*/\1/p' /tmp/rep.json)
t "ville de test = ville par defaut"       200 -X PUT -H "$HA" -H "$J" -d "{\"defaultCityId\":$V}" $MS4/admin/users/$USERID/preferences
grep -q "\"defaultCityId\":$V" /tmp/rep.json && echo "OK  defaultCityId=$V enregistre" || { echo "KO  defaultCityId non enregistre"; KO=1; }
t "MS1 : suppression de la ville"          204 -X DELETE -H "$HA" $MS1/admin/cities/$V
sleep 4   # l'evenement est asynchrone
t "relecture des favoris"                  200 -H "$HU" $MS4/users/me/favorites
grep -q "\"cityId\":$V[,}]" /tmp/rep.json && { echo "KO  le favori est toujours la"; KO=1; } || echo "OK  favori supprime par location.deleted"
t "relecture des preferences"              200 -H "$HU" $MS4/users/me/preferences
grep -q "\"defaultCityId\":$V" /tmp/rep.json && { echo "KO  defaultCityId toujours la"; KO=1; } || echo "OK  ville par defaut videe par location.deleted"
exit $KO
