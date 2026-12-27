# Script de vérification Keycloak pour SkyCast
Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "   VÉRIFICATION KEYCLOAK - SkyCast" -ForegroundColor Cyan
Write-Host "========================================`n" -ForegroundColor Cyan

function Test-Service {
    param(
        [string]$Name,
        [string]$Url
    )
    
    try {
        $response = Invoke-WebRequest $Url -UseBasicParsing -TimeoutSec 5 -ErrorAction Stop
        Write-Host "✅ $Name" -ForegroundColor Green -NoNewline
        Write-Host " - Statut: $($response.StatusCode)" -ForegroundColor Gray
        return $true
    }
    catch {
        Write-Host "❌ $Name" -ForegroundColor Red -NoNewline
        Write-Host " - Non accessible" -ForegroundColor Gray
        return $false
    }
}

# Test 1: Keycloak est accessible
Write-Host "1️⃣  Test de Keycloak..." -ForegroundColor Yellow
$keycloakOk = Test-Service "Keycloak" "http://localhost:8080"

if (-not $keycloakOk) {
    Write-Host "`n⚠️  PROBLÈME: Keycloak n'est pas démarré!" -ForegroundColor Red
    Write-Host "`n📝 Pour démarrer Keycloak:" -ForegroundColor Cyan
    Write-Host "   cd C:\keycloak\keycloak-26.8.2" -ForegroundColor White
    Write-Host "   bin\kc.bat start-dev`n" -ForegroundColor White
    exit 1
}

# Test 2: Realm SkyCast existe
Write-Host "`n2️⃣  Test du realm SkyCast..." -ForegroundColor Yellow
try {
    $realmConfig = Invoke-WebRequest "http://localhost:8080/realms/SkyCast/.well-known/openid-configuration" -UseBasicParsing | ConvertFrom-Json
    Write-Host "✅ Realm SkyCast existe" -ForegroundColor Green
    Write-Host "   Issuer: $($realmConfig.issuer)" -ForegroundColor Gray
}
catch {
    Write-Host "❌ Realm SkyCast n'existe pas!" -ForegroundColor Red
    Write-Host "`n📝 Pour créer le realm:" -ForegroundColor Cyan
    Write-Host "   1. Ouvrez http://localhost:8080/admin" -ForegroundColor White
    Write-Host "   2. Connectez-vous" -ForegroundColor White
    Write-Host "   3. Menu déroulant → Create realm" -ForegroundColor White
    Write-Host "   4. Resource file → keycloak/skycast-realm.json`n" -ForegroundColor White
    exit 1
}

# Test 3: Frontend est accessible
Write-Host "`n3️⃣  Test du frontend..." -ForegroundColor Yellow
$frontendOk = Test-Service "Frontend Angular" "http://localhost:4200"

if (-not $frontendOk) {
    Write-Host "`n⚠️  Le frontend n'est pas démarré" -ForegroundColor Yellow
    Write-Host "`n📝 Pour démarrer le frontend:" -ForegroundColor Cyan
    Write-Host "   cd Frontend" -ForegroundColor White
    Write-Host "   npm start`n" -ForegroundColor White
}

# Test 4: Gateway (optionnel)
Write-Host "`n4️⃣  Test de la Gateway (optionnel)..." -ForegroundColor Yellow
Test-Service "API Gateway" "http://localhost:8085/actuator/health" | Out-Null

# Résumé
Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "   RÉSUMÉ" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan

if ($keycloakOk) {
    Write-Host "`n✅ Keycloak fonctionne correctement!" -ForegroundColor Green
    Write-Host "`n📋 Configuration:" -ForegroundColor Cyan
    Write-Host "   • Keycloak: http://localhost:8080" -ForegroundColor White
    Write-Host "   • Realm: SkyCast" -ForegroundColor White
    Write-Host "   • Client: skycast-frontend" -ForegroundColor White
    
    Write-Host "`n🔍 ÉTAPES DE DEBUG:" -ForegroundColor Yellow
    Write-Host "   1. Ouvrez http://localhost:4200 dans votre navigateur" -ForegroundColor White
    Write-Host "   2. Ouvrez la console du navigateur (F12)" -ForegroundColor White
    Write-Host "   3. Cliquez sur 'Se connecter'" -ForegroundColor White
    Write-Host "   4. Regardez les messages d'erreur dans la console" -ForegroundColor White
    
    Write-Host "`n📄 Guide complet: DEBUG_BOUTON_CONNECTER.md" -ForegroundColor Cyan
    Write-Host "`n💡 Erreurs possibles:" -ForegroundColor Yellow
    Write-Host "   • invalid_redirect_uri → Vérifier la config du client" -ForegroundColor Gray
    Write-Host "   • Client not found → Le client n'existe pas dans Keycloak" -ForegroundColor Gray
    Write-Host "   • CORS error → Problème de configuration CORS" -ForegroundColor Gray
    
    Write-Host "`n🔧 Test rapide:" -ForegroundColor Cyan
    Write-Host "   Ouvrez la console du navigateur (F12) et vérifiez les erreurs.`n" -ForegroundColor White
}
else {
    Write-Host "`n❌ Des services ne fonctionnent pas!" -ForegroundColor Red
    Write-Host "Consultez les instructions ci-dessus.`n" -ForegroundColor Yellow
}
