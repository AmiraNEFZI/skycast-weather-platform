# Keycloak avec le realm SkyCast deja inclus (contexte de build : racine du projet)
FROM quay.io/keycloak/keycloak:26.8.2
# Dossier de la base, cree ici pour que le volume appartienne a l utilisateur keycloak
RUN mkdir -p /opt/keycloak/data/h2
# Le fichier doit s appeler <nom du realm>-realm.json, sinon Keycloak refuse de demarrer
COPY keycloak/realm-export.json /opt/keycloak/data/import/SkyCast-realm.json
COPY docker/keycloak/creer-utilisateurs-test.sh /opt/keycloak/creer-utilisateurs-test.sh
