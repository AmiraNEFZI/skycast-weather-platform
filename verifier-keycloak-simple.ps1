# Script de verification Keycloak pour SkyCast
Write-Host "`nVERIFICATION KEYCLOAK - SkyCast`n" -ForegroundColor Cyan

function Test-Service {
    param([string]$Name, [string]$Url)
    try {
        $response = Invoke-WebRequest $Url -UseBasicParsing -TimeoutSec 5 -ErrorAction Stop
        Write-Host "OK $Name - Statut: $($response.StatusCode)" -ForegroundColor Green
        return $true
    }
    catch {
        Write-Host "ERREUR $Name - Non accessible" -ForegroundColor Red
        return $false
    }
}

Write-Host "1. Test de Keycloak..." -ForegroundColor Yellow
$keycloakOk = Test-Service "Keycloak" "http://localhost:8080"

if (-not $keycloakOk) {
    Write-Host "`nPROBLEME: Keycloak n'est pas demarre!" -ForegroundColor Red
    Write-Host "Pour demarrer: cd C:\keycloak\keycloak-26.8.2 puis bin\kc.bat start-dev" -ForegroundColor White
    exit 1
}

Write-Host "`n2. Test du realm SkyCast..." -ForegroundColor Yellow
try {
    $realmConfig = Invoke-WebRequest "http://localhost:8080/realms/SkyCast/.well-known/openid-configuration" -UseBasicParsing | ConvertFrom-Json
    Write-Host "OK Realm SkyCast existe" -ForegroundColor Green
    Write-Host "Issuer: $($realmConfig.issuer)" -ForegroundColor Gray
}
catch {
    Write-Host "ERREUR Realm SkyCast n'existe pas!" -ForegroundColor Red
    Write-Host "Ouvrez http://localhost:8080/admin et importez keycloak/skycast-realm.json" -ForegroundColor White
    exit 1
}

Write-Host "`n3. Test du frontend..." -ForegroundColor Yellow
$frontendOk = Test-Service "Frontend" "http://localhost:4200"

if (-not $frontendOk) {
    Write-Host "Le frontend n'est pas demarre. Pour demarrer: cd Frontend puis npm start" -ForegroundColor Yellow
}

Write-Host "`n4. Test de la Gateway (optionnel)..." -ForegroundColor Yellow
Test-Service "Gateway" "http://localhost:8085/actuator/health" | Out-Null

Write-Host "`nRESUME:" -ForegroundColor Cyan
Write-Host "Keycloak fonctionne correctement!" -ForegroundColor Green
Write-Host "`nETAPES DE DEBUG:" -ForegroundColor Yellow
Write-Host "1. Ouvrez http://localhost:4200" -ForegroundColor White
Write-Host "2. Ouvrez la console du navigateur (F12)" -ForegroundColor White
Write-Host "3. Cliquez sur 'Se connecter'" -ForegroundColor White
Write-Host "4. Regardez les erreurs dans la console" -ForegroundColor White
Write-Host "`nGuide complet: DEBUG_BOUTON_CONNECTER.md`n" -ForegroundColor Cyan
