# SOLUTION COMPLÈTE POUR FIXER MS1 DANS INTELLIJ

## Problème
IntelliJ n'indexe pas les dépendances Maven de MS1 (Spring Boot 4.2.0, Spring Cloud 2026.0.0)

## Solution étape par étape

### 1. FERME IntelliJ complètement

### 2. Supprime les caches IntelliJ de MS1
```cmd
cd Backend\location-service
rmdir /s /q .idea
rmdir /s /q target
```

### 3. Dans le terminal (PowerShell), force Maven à télécharger TOUTES les dépendances
```powershell
cd Backend\location-service
.\mvnw.cmd dependency:purge-local-repository
.\mvnw.cmd dependency:resolve
.\mvnw.cmd clean compile
```

### 4. Ouvre IntelliJ
- File → Open → Sélectionne `Backend/location-service/pom.xml`
- Choisis "Open as Project"

### 5. Attends l'indexation complète
- En bas à droite, attends que "Indexing..." finisse (peut prendre 2-5 minutes)
- Maven doit dire "Downloaded from central..." pour toutes les dépendances

### 6. Force le reload Maven
- View → Tool Windows → Maven
- Clique sur l'icône "Reload All Maven Projects" (flèche circulaire)

### 7. Vérifie la configuration
- File → Project Structure (Ctrl+Alt+Shift+S)
  - Project SDK: 17
  - Language level: 17
- File → Settings → Build, Execution, Deployment → Compiler → Java Compiler
  - Project bytecode version: 17

### 8. Build → Rebuild Project

## Si ça ne marche TOUJOURS PAS

Exécute cette commande pour forcer IntelliJ à revoir tout :
```
File → Invalidate Caches → Clear file system cache and Local History → Invalidate and Restart
```

Après redémarrage, recommence à l'étape 6.

## Test final
Ouvre `IrrigationClient.java` - tu NE dois PAS voir d'erreur rouge sur `@FeignClient`
