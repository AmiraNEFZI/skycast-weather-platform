@echo off
REM Start Keycloak with Java 17

cd /d "C:\keycloak\keycloak-26.8.4\keycloak-26.8.4\"

set KC_DB=postgres
set KC_DB_URL=jdbc:postgresql://localhost:5432/keycloak
set KC_DB_USERNAME=postgres
set KC_DB_PASSWORD=postgres
set KC_HEALTH_ENABLED=true
set KC_METRICS_ENABLED=true
set KC_HTTP_RELATIVE_PATH=/
set KC_HOSTNAME_STRICT=false
set KC_PROXY=edge

echo Starting Keycloak with Java 17...
"C:\Program Files\Java\jdk-17\bin\java.exe" -jar bin\kc.bat start-dev --import-realm

pause
