# Script de vérification de l'infrastructure SkyCast
Write-Host "=== Vérification de l'infrastructure SkyCast ===" -ForegroundColor Cyan

# Vérifier Java
Write-Host "`n1. Vérification Java..." -ForegroundColor Yellow
try {
    $javaVersion = java -version 2>&1 | Select-String "version" | Select-Object -First 1
    Write-Host "✅ Java installé : $javaVersion" -ForegroundColor Green
} catch {
    Write-Host "❌ Java non trouvé ! Installe Java 17 ou supérieur" -ForegroundColor Red
}

# Vérifier Node.js
Write-Host "`n2. Vérification Node.js..." -ForegroundColor Yellow
try {
    $nodeVersion = node --version
    Write-Host "✅ Node.js installé : $nodeVersion" -ForegroundColor Green
} catch {
    Write-Host "❌ Node.js non trouvé ! Installe Node.js 22+" -ForegroundColor Red
}

# Vérifier MongoDB
Write-Host "`n3. Vérification MongoDB..." -ForegroundColor Yellow
try {
    $mongoTest = mongosh --eval "db.version()" --quiet 2>&1
    if ($LASTEXITCODE -eq 0) {
        Write-Host "✅ MongoDB fonctionne" -ForegroundColor Green
    } else {
        Write-Host "❌ MongoDB ne répond pas" -ForegroundColor Red
    }
} catch {
    Write-Host "❌ MongoDB non trouvé ou non démarré" -ForegroundColor Red
}

# Vérifier PostgreSQL
Write-Host "`n4. Vérification PostgreSQL..." -ForegroundColor Yellow
$pgPort = Get-NetTCPConnection -LocalPort 5432 -ErrorAction SilentlyContinue
if ($pgPort) {
    Write-Host "✅ PostgreSQL écoute sur le port 5432" -ForegroundColor Green
} else {
    Write-Host "❌ PostgreSQL ne semble pas démarré (port 5432 fermé)" -ForegroundColor Red
}

# Vérifier RabbitMQ
Write-Host "`n5. Vérification RabbitMQ..." -ForegroundColor Yellow
$rabbitPort = Get-NetTCPConnection -LocalPort 5672 -ErrorAction SilentlyContinue
if ($rabbitPort) {
    Write-Host "✅ RabbitMQ écoute sur le port 5672" -ForegroundColor Green
    Write-Host "   Interface UI : http://localhost:15672 (guest/guest)" -ForegroundColor Cyan
} else {
    Write-Host "❌ RabbitMQ ne semble pas démarré (port 5672 fermé)" -ForegroundColor Red
}

# Vérifier les ports utilisés
Write-Host "`n6. Vérification des ports requis..." -ForegroundColor Yellow
$portsRequis = @{
    8761 = "Eureka"
    8081 = "MS1 (Location)"
    8033 = "MS3 (Forecast)"
    9082 = "MS2 (Irrigation)"
    8084 = "MS4 (Favorites)"
    8085 = "Gateway"
    4200 = "Frontend"
}

$portsOccupes = @()
foreach ($port in $portsRequis.Keys) {
    $connexion = Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue
    if ($connexion) {
        $portsOccupes += "$port ($($portsRequis[$port]))"
    }
}

if ($portsOccupes.Count -eq 0) {
    Write-Host "✅ Tous les ports requis sont disponibles" -ForegroundColor Green
} else {
    Write-Host "⚠️  Ports déjà occupés :" -ForegroundColor Yellow
    foreach ($port in $portsOccupes) {
        Write-Host "   - $port" -ForegroundColor Yellow
    }
    Write-Host "   Arrête les services avant de démarrer" -ForegroundColor Yellow
}

Write-Host "`n=== Vérification terminée ===" -ForegroundColor Cyan
Write-Host "Si tout est ✅, tu peux lancer les services dans l'ordre indiqué dans LANCER_TOUS_LES_SERVICES.md" -ForegroundColor Green
