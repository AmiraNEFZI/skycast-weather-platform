#!/bin/bash
# Script pour configurer Keycloak avec le realm SkyCast

echo "🔐 Configuration de Keycloak pour SkyCast..."

# Attendre que Keycloak soit prêt
echo "⏳ Attente du démarrage de Keycloak..."
until curl -s http://localhost:8080/health/ready > /dev/null; do
  sleep 2
done
echo "✅ Keycloak est prêt!"

# Variables
KEYCLOAK_URL="http://localhost:8080"
ADMIN_USER="admin"
ADMIN_PASS="admin"
REALM_NAME="SkyCast"
CLIENT_ID="skycast-frontend"

# Obtenir le token admin
echo "🔑 Authentification admin..."
TOKEN=$(curl -s -X POST "$KEYCLOAK_URL/realms/master/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "username=$ADMIN_USER" \
  -d "password=$ADMIN_PASS" \
  -d "grant_type=password" \
  -d "client_id=admin-cli" | jq -r '.access_token')

if [ -z "$TOKEN" ] || [ "$TOKEN" = "null" ]; then
  echo "❌ Erreur: Impossible d'obtenir le token admin"
  exit 1
fi

# Vérifier si le realm existe déjà
REALM_EXISTS=$(curl -s -H "Authorization: Bearer $TOKEN" \
  "$KEYCLOAK_URL/admin/realms/$REALM_NAME" -o /dev/null -w '%{http_code}')

if [ "$REALM_EXISTS" = "200" ]; then
  echo "ℹ️  Le realm $REALM_NAME existe déjà"
else
  # Créer le realm
  echo "🏗️  Création du realm $REALM_NAME..."
  curl -s -X POST "$KEYCLOAK_URL/admin/realms" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{
      "realm": "'"$REALM_NAME"'",
      "enabled": true,
      "displayName": "SkyCast Platform",
      "registrationAllowed": true,
      "registrationEmailAsUsername": false,
      "rememberMe": true,
      "verifyEmail": false,
      "loginWithEmailAllowed": true,
      "duplicateEmailsAllowed": false,
      "resetPasswordAllowed": true,
      "editUsernameAllowed": false,
      "bruteForceProtected": true
    }'
  echo "✅ Realm créé!"
fi

# Créer ou vérifier le client
echo "🔧 Configuration du client $CLIENT_ID..."
CLIENT_EXISTS=$(curl -s -H "Authorization: Bearer $TOKEN" \
  "$KEYCLOAK_URL/admin/realms/$REALM_NAME/clients?clientId=$CLIENT_ID" | jq -r '.[0].id')

if [ -z "$CLIENT_EXISTS" ] || [ "$CLIENT_EXISTS" = "null" ]; then
  curl -s -X POST "$KEYCLOAK_URL/admin/realms/$REALM_NAME/clients" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{
      "clientId": "'"$CLIENT_ID"'",
      "enabled": true,
      "publicClient": true,
      "redirectUris": ["http://localhost:4200/*"],
      "webOrigins": ["http://localhost:4200"],
      "directAccessGrantsEnabled": true,
      "standardFlowEnabled": true,
      "implicitFlowEnabled": false
    }'
  echo "✅ Client créé!"
  
  # Récupérer l'ID du client nouvellement créé
  CLIENT_EXISTS=$(curl -s -H "Authorization: Bearer $TOKEN" \
    "$KEYCLOAK_URL/admin/realms/$REALM_NAME/clients?clientId=$CLIENT_ID" | jq -r '.[0].id')
fi

# Créer les rôles realm
echo "👥 Création des rôles..."
for ROLE in "ROLE_USER" "ROLE_ADMIN"; do
  ROLE_EXISTS=$(curl -s -H "Authorization: Bearer $TOKEN" \
    "$KEYCLOAK_URL/admin/realms/$REALM_NAME/roles/$ROLE" -o /dev/null -w '%{http_code}')
  
  if [ "$ROLE_EXISTS" != "200" ]; then
    curl -s -X POST "$KEYCLOAK_URL/admin/realms/$REALM_NAME/roles" \
      -H "Authorization: Bearer $TOKEN" \
      -H "Content-Type: application/json" \
      -d '{
        "name": "'"$ROLE"'",
        "description": "'"$ROLE"' role for SkyCast"
      }'
    echo "✅ Rôle $ROLE créé!"
  fi
done

# Créer un utilisateur admin de test
echo "👤 Création de l'utilisateur admin de test..."
ADMIN_TEST_EXISTS=$(curl -s -H "Authorization: Bearer $TOKEN" \
  "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users?username=admin@skycast.tn" | jq -r '.[0].id')

if [ -z "$ADMIN_TEST_EXISTS" ] || [ "$ADMIN_TEST_EXISTS" = "null" ]; then
  ADMIN_USER_ID=$(curl -s -X POST "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{
      "username": "admin@skycast.tn",
      "email": "admin@skycast.tn",
      "firstName": "Admin",
      "lastName": "SkyCast",
      "enabled": true,
      "emailVerified": true
    }' -D - | grep -i location | sed 's/.*\///' | tr -d '\r')
  
  # Définir le mot de passe
  curl -s -X PUT "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users/$ADMIN_USER_ID/reset-password" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{
      "type": "password",
      "value": "admin123",
      "temporary": false
    }'
  
  # Assigner les rôles
  ROLE_ADMIN_ID=$(curl -s -H "Authorization: Bearer $TOKEN" \
    "$KEYCLOAK_URL/admin/realms/$REALM_NAME/roles/ROLE_ADMIN" | jq -r '.id')
  ROLE_USER_ID=$(curl -s -H "Authorization: Bearer $TOKEN" \
    "$KEYCLOAK_URL/admin/realms/$REALM_NAME/roles/ROLE_USER" | jq -r '.id')
  
  curl -s -X POST "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users/$ADMIN_USER_ID/role-mappings/realm" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '[
      {"id": "'"$ROLE_ADMIN_ID"'", "name": "ROLE_ADMIN"},
      {"id": "'"$ROLE_USER_ID"'", "name": "ROLE_USER"}
    ]'
  
  echo "✅ Utilisateur admin créé: admin@skycast.tn / admin123"
fi

# Créer un utilisateur normal de test
echo "👤 Création de l'utilisateur normal de test..."
USER_TEST_EXISTS=$(curl -s -H "Authorization: Bearer $TOKEN" \
  "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users?username=user@skycast.tn" | jq -r '.[0].id')

if [ -z "$USER_TEST_EXISTS" ] || [ "$USER_TEST_EXISTS" = "null" ]; then
  USER_ID=$(curl -s -X POST "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{
      "username": "user@skycast.tn",
      "email": "user@skycast.tn",
      "firstName": "Utilisateur",
      "lastName": "Test",
      "enabled": true,
      "emailVerified": true
    }' -D - | grep -i location | sed 's/.*\///' | tr -d '\r')
  
  # Définir le mot de passe
  curl -s -X PUT "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users/$USER_ID/reset-password" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{
      "type": "password",
      "value": "user123",
      "temporary": false
    }'
  
  # Assigner le rôle USER
  ROLE_USER_ID=$(curl -s -H "Authorization: Bearer $TOKEN" \
    "$KEYCLOAK_URL/admin/realms/$REALM_NAME/roles/ROLE_USER" | jq -r '.id')
  
  curl -s -X POST "$KEYCLOAK_URL/admin/realms/$REALM_NAME/users/$USER_ID/role-mappings/realm" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '[
      {"id": "'"$ROLE_USER_ID"'", "name": "ROLE_USER"}
    ]'
  
  echo "✅ Utilisateur normal créé: user@skycast.tn / user123"
fi

echo ""
echo "🎉 Configuration Keycloak terminée!"
echo ""
echo "📋 Informations de connexion:"
echo "   👤 Admin:  admin@skycast.tn / admin123"
echo "   👤 User:   user@skycast.tn / user123"
echo ""
echo "🌐 Keycloak Admin: http://localhost:8080"
echo "   Username: admin"
echo "   Password: admin"
