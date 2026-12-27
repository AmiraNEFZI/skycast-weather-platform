# Configuration IntelliJ pour MS1 (Location Service)

## ✅ État actuel
- Maven compile parfaitement en ligne de commande : `BUILD SUCCESS`
- Toutes les dépendances Spring Boot 4.2.0 et Spring Cloud 2026.0.0 sont téléchargées
- Java 17 est correctement configuré

## 🎯 Objectif
Faire reconnaître MS1 par IntelliJ comme un projet Maven avec toutes les dépendances résolues.

---

## ÉTAPE 1 : Fermer complètement IntelliJ
1. Ferme **tous les projets** ouverts dans IntelliJ
2. Quitte IntelliJ complètement (File → Exit)

---

## ÉTAPE 2 : Ouvrir MS1 comme projet Maven

### Option A : Ouvrir le fichier pom.xml (RECOMMANDÉ)
1. Lance IntelliJ IDEA
2. Sur l'écran d'accueil, clique sur **"Open"**
3. Navigue vers : `C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\location-service`
4. Sélectionne le fichier **`pom.xml`** (PAS le dossier, le fichier pom.xml)
5. IntelliJ va demander **"Open as Project"** → Clique **YES**
6. Une popup apparaîtra : **"Open as: Project / Maven Project"** → Choisis **"Maven Project"**

### Option B : Importer depuis le dossier
1. File → New → Project from Existing Sources
2. Sélectionne le dossier `location-service`
3. Choisis **"Import project from external model"** → **Maven**
4. Clique **Finish**

---

## ÉTAPE 3 : Attendre l'indexation Maven

**C'EST L'ÉTAPE CRITIQUE !**

1. IntelliJ va commencer à indexer le projet
2. En bas à droite, tu verras une barre de progression : **"Importing Maven Projects..."** ou **"Indexing..."**
3. **ATTENDS que l'indexation soit 100% terminée** (peut prendre 2-5 minutes)
4. IntelliJ va télécharger toutes les dépendances depuis les repositories Spring Milestones/Snapshots

**Signes que c'est en cours :**
- Barre de progression en bas à droite
- Icône de synchronisation qui tourne dans la barre d'outils Maven

---

## ÉTAPE 4 : Vérifier la structure du projet

Une fois l'indexation terminée :

1. Ouvre la vue **"Project"** (Alt+1)
2. Tu dois voir :
   ```
   location-service
   ├── src/main/java
   │   └── com.ms1.ms1
   ├── src/main/resources
   ├── External Libraries (avec toutes les dépendances Spring)
   └── pom.xml
   ```
3. Ouvre un fichier Java (par exemple `Ms1Application.java`)
4. Les imports `org.springframework.*` **NE doivent PLUS être en rouge**

---

## ÉTAPE 5 : Configurer le SDK du projet

1. File → Project Structure (Ctrl+Alt+Shift+S)
2. Onglet **"Project"** :
   - **SDK** : Java 17 (si pas listé, clique "Add SDK" → télécharge JDK 17)
   - **Language level** : 17 - Sealed types, always-strict floating-point semantics
3. Onglet **"Modules"** :
   - Vérifie que `ms1` est listé comme module
   - **Language level** : 17 (Project default)
4. Clique **Apply** puis **OK**

---

## ÉTAPE 6 : Recharger le projet Maven (si besoin)

Si les dépendances sont toujours en rouge :

1. Ouvre la vue **"Maven"** (clic sur l'onglet Maven à droite)
2. Clic droit sur `ms1` → **Reload project**
3. OU clique sur l'icône de refresh (🔄) dans la toolbar Maven

---

## ÉTAPE 7 : Configurer la Run Configuration

1. Ouvre `src/main/java/com/ms1/ms1/Ms1Application.java`
2. Clic droit sur la classe → **"Run 'Ms1Application'"** (première fois)
3. IntelliJ va créer une Run Configuration automatiquement
4. Arrête l'exécution (l'app va crasher car pas de DB configurée, c'est normal)
5. Run → Edit Configurations
6. Sélectionne **"Ms1Application"**
7. Dans **"Environment variables"**, ajoute :
   ```
   DB_URL=jdbc:postgresql://localhost:5432/skycast_location;DB_USERNAME=postgres;DB_PASSWORD=TON_MOT_DE_PASSE
   ```
   (Remplace `TON_MOT_DE_PASSE` par ton vrai mot de passe PostgreSQL)
8. Clique **Apply** puis **OK**

---

## ÉTAPE 8 : Vérifier que tout fonctionne

1. **Test de compilation IntelliJ** :
   - Build → Build Project (Ctrl+F9)
   - Tu ne dois avoir **AUCUNE erreur** dans la console Build

2. **Test d'exécution** :
   - Assure-toi que PostgreSQL tourne et que la base `skycast_location` existe
   - Run → Run 'Ms1Application'
   - L'application doit démarrer sans erreur
   - Vérifie dans les logs : `Started Ms1Application in X seconds`

3. **Test de santé** :
   - Ouvre un navigateur : http://localhost:8081/actuator/health
   - Tu dois voir : `{"status":"UP"}`

---

## 🔧 Troubleshooting

### Problème : "Cannot resolve symbol springframework"
**Cause** : IntelliJ n'a pas terminé l'indexation Maven

**Solution** :
1. Attends que la barre de progression en bas disparaisse complètement
2. File → Invalidate Caches → Invalidate and Restart
3. Maven (view) → Reload project

---

### Problème : "Dependency not found"
**Cause** : Les repositories Spring Milestones/Snapshots ne sont pas configurés

**Solution** :
1. Vérifie que `pom.xml` contient bien les `<repositories>` (lignes 20-44)
2. Maven → Reload project
3. OU en ligne de commande : `.\mvnw.cmd clean install -U`

---

### Problème : "Records not supported in source 7"
**Cause** : IntelliJ utilise une mauvaise version du langage

**Solution** :
1. File → Project Structure
2. Project → Language level → 17
3. Modules → ms1 → Language level → 17 (Project default)

---

### Problème : "Release version 5 not supported"
**Cause** : Maven utilise un ancien JDK dans IntelliJ

**Solution** :
1. Settings → Build, Execution, Deployment → Build Tools → Maven → Runner
2. **JRE** : Choisis Java 17
3. Apply → OK

---

## 📋 Checklist finale

Avant de lancer MS1, vérifie :
- ✅ IntelliJ a terminé l'indexation (aucune barre de progression)
- ✅ Les imports Spring ne sont plus en rouge
- ✅ Build → Build Project réussit sans erreur
- ✅ PostgreSQL tourne avec la base `skycast_location` créée
- ✅ Les variables d'environnement sont configurées dans Run Configuration
- ✅ Eureka tourne sur http://localhost:8761

---

## 🚀 Une fois MS1 configuré

Suis le guide principal : `LANCER_TOUS_LES_SERVICES.md`

Ordre de lancement :
1. Eureka (8761)
2. MS1 (8081) ← **TU ES ICI**
3. MS3 (8033)
4. MS2 (9082)
5. MS4 (8084)
6. Gateway (8085)
7. Frontend (4200)
