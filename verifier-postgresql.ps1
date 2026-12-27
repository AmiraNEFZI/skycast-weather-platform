# Script de vérification PostgreSQL pour MS1

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "  VÉRIFICATION POSTGRESQL POUR MS1" -ForegroundColor Cyan
Write-Host "========================================`n" -ForegroundColor Cyan

# Fonction pour afficher un résultat
function Show-Result {
    param($test, $result, $details = "")
    if ($result) {
        Write-Host "[OK]" -ForegroundColor Green -NoNewline
        Write-Host " $test" -ForegroundColor White
        if ($details) { Write-Host "     $details" -ForegroundColor Gray }
    } else {
        Write-Host "[ERREUR]" -ForegroundColor Red -NoNewline
        Write-Host " $test" -ForegroundColor White
        if ($details) { Write-Host "     $details" -ForegroundColor Yellow }
    }
}

# 1. Vérifier si PostgreSQL est installé
Write-Host "1. Installation PostgreSQL..." -ForegroundColor Yellow
$pgService = Get-Service -Name "postgresql*" -ErrorAction SilentlyContinue
if ($pgService) {
    Show-Result "PostgreSQL est installé" $true "Service: $($pgService.Name)"
    
    # Vérifier si le service tourne
    if ($pgService.Status -eq "Running") {
        Show-Result "PostgreSQL est démarré" $true "État: $($pgService.Status)"
    } else {
        Show-Result "PostgreSQL n'est pas démarré" $false "État: $($pgService.Status) - Démarre-le via services.msc"
    }
} else {
    Show-Result "PostgreSQL n'est pas installé" $false "Installe PostgreSQL depuis https://www.postgresql.org/download/"
}

Write-Host ""

# 2. Vérifier le port 5432
Write-Host "2. Port PostgreSQL 5432..." -ForegroundColor Yellow
$port5432 = Get-NetTCPConnection -LocalPort 5432 -ErrorAction SilentlyContinue
if ($port5432) {
    Show-Result "Port 5432 est utilisé (PostgreSQL écoute)" $true
} else {
    Show-Result "Port 5432 est libre" $false "PostgreSQL n'écoute pas sur le port 5432"
}

Write-Host ""

# 3. Vérifier si psql est dans le PATH
Write-Host "3. Outil psql..." -ForegroundColor Yellow
$psqlPath = Get-Command psql -ErrorAction SilentlyContinue
if ($psqlPath) {
    Show-Result "psql est dans le PATH" $true "Chemin: $($psqlPath.Source)"
    
    # Essayer de se connecter (demande le mot de passe)
    Write-Host "`n   Test de connexion à PostgreSQL..." -ForegroundColor Cyan
    Write-Host "   (Si demandé, entre le mot de passe de l'utilisateur 'postgres')" -ForegroundColor Gray
    
    $dbCheck = psql -U postgres -d postgres -c "SELECT version();" 2>&1
    if ($LASTEXITCODE -eq 0) {
        Show-Result "Connexion PostgreSQL réussie" $true
        
        # Vérifier si la base skycast_location existe
        Write-Host "`n4. Base de données skycast_location..." -ForegroundColor Yellow
        $dbExists = psql -U postgres -d postgres -t -c "SELECT 1 FROM pg_database WHERE datname='skycast_location';" 2>&1
        
        if ($dbExists -match "1") {
            Show-Result "Base 'skycast_location' existe" $true "✅ MS1 peut se connecter"
        } else {
            Show-Result "Base 'skycast_location' n'existe pas" $false "Crée-la avec: psql -U postgres -c `"CREATE DATABASE skycast_location;`""
        }
    } else {
        Show-Result "Connexion PostgreSQL échouée" $false "Vérifie le mot de passe de l'utilisateur 'postgres'"
    }
} else {
    Show-Result "psql n'est pas dans le PATH" $false "Ajoute PostgreSQL\bin au PATH ou utilise pgAdmin"
    
    # Chercher psql dans les emplacements communs
    $commonPaths = @(
        "C:\Program Files\PostgreSQL\*\bin\psql.exe",
        "C:\Program Files (x86)\PostgreSQL\*\bin\psql.exe"
    )
    
    foreach ($path in $commonPaths) {
        $found = Get-ChildItem -Path $path -ErrorAction SilentlyContinue
        if ($found) {
            Write-Host "     Trouvé dans: $($found.FullName)" -ForegroundColor Gray
            Write-Host "     Ajoute ce dossier au PATH système" -ForegroundColor Yellow
            break
        }
    }
}

Write-Host ""

# 5. Afficher la configuration attendue par MS1
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  CONFIGURATION MS1 REQUISE" -ForegroundColor Cyan
Write-Host "========================================`n" -ForegroundColor Cyan

Write-Host "Variables d'environnement pour IntelliJ Run Configuration:" -ForegroundColor White
Write-Host ""
Write-Host "DB_URL=jdbc:postgresql://localhost:5432/skycast_location" -ForegroundColor Green
Write-Host "DB_USERNAME=postgres" -ForegroundColor Green
Write-Host "DB_PASSWORD=TON_MOT_DE_PASSE_ICI" -ForegroundColor Green
Write-Host ""
Write-Host "(Remplace TON_MOT_DE_PASSE_ICI par le vrai mot de passe)" -ForegroundColor Yellow

Write-Host "`n========================================" -ForegroundColor Cyan
Write-Host "  CRÉATION DE LA BASE SI MANQUANTE" -ForegroundColor Cyan
Write-Host "========================================`n" -ForegroundColor Cyan

Write-Host "Option 1 - Via psql (ligne de commande):" -ForegroundColor White
Write-Host "  psql -U postgres -c `"CREATE DATABASE skycast_location;`"" -ForegroundColor Green
Write-Host ""
Write-Host "Option 2 - Via pgAdmin:" -ForegroundColor White
Write-Host "  1. Ouvre pgAdmin" -ForegroundColor Gray
Write-Host "  2. Connecte-toi au serveur PostgreSQL" -ForegroundColor Gray
Write-Host "  3. Clic droit sur 'Databases' → Create → Database" -ForegroundColor Gray
Write-Host "  4. Nom: skycast_location" -ForegroundColor Gray
Write-Host "  5. Owner: postgres" -ForegroundColor Gray
Write-Host "  6. Save" -ForegroundColor Gray

Write-Host "`n========================================`n" -ForegroundColor Cyan
