@echo off
echo ========================================
echo Starting Keycloak with Persistent Storage
echo ========================================

REM Set admin credentials (NEW variable names)
set KC_BOOTSTRAP_ADMIN_USERNAME=admin
set KC_BOOTSTRAP_ADMIN_PASSWORD=admin

REM Set database connection
set KC_DB=postgres
set KC_DB_USERNAME=postgres
set KC_DB_PASSWORD=postgres
set KC_DB_URL=jdbc:postgresql://localhost:5432/keycloak

echo.
echo Admin User: admin / admin
echo Database: PostgreSQL (localhost:5432/keycloak)
echo.
echo Starting Keycloak...
echo.

cd C:\keycloak\keycloak-26.8.4\keycloak-26.8.4\bin
kc.bat start-dev --db=postgres --db-username=postgres --db-password=postgres --db-url=jdbc:postgresql://localhost:5432/keycloak

pause
