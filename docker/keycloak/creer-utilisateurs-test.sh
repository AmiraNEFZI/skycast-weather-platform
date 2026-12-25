#!/bin/bash
# Cree les utilisateurs de TEST dans le realm SkyCast (l'export ne contient pas d'utilisateurs).
# Usage : docker compose exec keycloak bash /opt/keycloak/creer-utilisateurs-test.sh
# Comptes de demonstration uniquement, jamais en production.
KCADM=/opt/keycloak/bin/kcadm.sh
CFG=/tmp/kcadm.config

$KCADM config credentials --config $CFG --server http://localhost:8080 --realm master \
  --user "$KC_BOOTSTRAP_ADMIN_USERNAME" --password "$KC_BOOTSTRAP_ADMIN_PASSWORD" || exit 1

creer() { # nom, mot de passe, role
  $KCADM create users --config $CFG -r SkyCast -s username="$1" -s enabled=true \
    -s email="$1@skycast.test" -s emailVerified=true -s firstName="$1" -s lastName=Test \
    || echo "$1 existe peut-etre deja, on continue"
  $KCADM set-password --config $CFG -r SkyCast --username "$1" --new-password "$2" || exit 1
  $KCADM add-roles --config $CFG -r SkyCast --uusername "$1" --rolename "$3" || exit 1
  echo "OK : $1 (role $3)"
}

creer user1  user1  user
creer admin1 admin1 admin
