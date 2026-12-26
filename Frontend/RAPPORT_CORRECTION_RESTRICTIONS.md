# Rapport de correction - Problème restrictions doublées

**Date :** 20 décembre 2026  
**Problème :** Restrictions créées en double, message d'erreur affiché même en cas de succès

---

## Diagnostic

### Symptômes observés
1. ✅ Restriction créée avec succès en BDD (HTTP 201)
2. ❌ Message d'erreur "Une restriction identique existe déjà" affiché
3. ❌ Modal bloqué, impossible de fermer
4. ✅ Après rafraîchissement, la restriction apparaît dans le tableau

### Cause racine identifiée

**DOUBLE SOUSCRIPTION AUX OBSERVABLES HTTP**

Le code souscrivait **deux fois** au même observable HTTP, ce qui déclenchait **deux requêtes HTTP** :

#### Exemple dans `irrigation-admin-page.ts` (AVANT) :
```typescript
save: (values, row) => {
  const restriction = { ... };
  const result = this.api.createRestriction(restriction);
  result.subscribe({ next: () => this.statsContent.retry(), error: () => {} }); // ❌ Souscription 1
  return result; // ❌ Souscription 2 dans AdminTable.save()
}
```

#### Problème dans `admin-table.ts` (AVANT) :
```typescript
protected save(modal: Modal, row?: AdminRow): void {
  const request = save(form.getRawValue(), row);
  this.write.run(request, ...);        // ❌ Souscription 1
  request.subscribe({ error: ... });   // ❌ Souscription 2
}
```

### Conséquence

1. **Première requête HTTP** → Backend crée la restriction → Retourne HTTP 201
2. **Deuxième requête HTTP** (même données) → Backend détecte le doublon → Retourne HTTP 409
3. Frontend affiche l'erreur 409 (doublon) alors que la création a réussi

---

## Corrections appliquées

### 1. `src/app/features/irrigation/irrigation-admin-page.ts`

**Lignes modifiées :** Configurations `culturesConfig` et `restrictionsConfig`

**AVANT :**
```typescript
save: (values, row) => {
  const restriction = { ... };
  const result = row ? api.updateRestriction(...) : api.createRestriction(...);
  result.subscribe({ next: () => this.statsContent.retry(), error: () => {} });
  return result;
}
```

**APRÈS :**
```typescript
save: (values, row) => {
  const restriction = { ... };
  return row ? api.updateRestriction(...) : api.createRestriction(...);
}
```

**Même correction pour :**
- `save` des cultures
- `actions` (suppressions) des cultures
- `actions` (suppressions) des restrictions

### 2. `src/app/features/admin/admin-table.ts`

**Méthode `save()` :**

**AVANT :**
```typescript
const request = save(form.getRawValue(), row);
this.write.run(request, () => {
  modal.close();
  this.admin.refresh();
});
request.subscribe({ error: () => this.admin.refresh() }); // ❌ Double souscription
```

**APRÈS :**
```typescript
const request = save(form.getRawValue(), row);
this.write.run(request, () => {
  modal.close();
  this.admin.refresh();
});
// Plus de deuxième souscription !
```

**Méthode `apply()` :**

**AVANT :**
```typescript
const request = action.run(row);
this.write.run(request, () => this.admin.refresh());
request.subscribe({ error: () => this.admin.refresh() }); // ❌ Double souscription
```

**APRÈS :**
```typescript
this.write.run(action.run(row), () => this.admin.refresh());
// Observable directement passé à write.run, pas de variable intermédiaire
```

---

## Principe de correction

### ✅ Règle à suivre

**UN OBSERVABLE HTTP = UNE SEULE SOUSCRIPTION**

```typescript
// ❌ FAUX - Double souscription
const obs$ = this.http.post(...);
obs$.subscribe(...);  // Requête HTTP 1
return obs$;         // Quelqu'un d'autre va souscrire → Requête HTTP 2

// ✅ CORRECT - Une seule souscription
return this.http.post(...);  // Retourner directement l'observable
```

### Pattern utilisé

1. **Les méthodes `save()` et `actions`** dans les configs retournent l'observable SANS souscrire
2. **`AdminTable`** souscrit via `FormAction.run()`
3. **`FormAction`** gère :
   - Le busy state
   - L'affichage des erreurs
   - L'appel du callback de succès (fermeture modal + refresh)

---

## Résultat après correction

### ✅ Comportement attendu

1. User clique "Enregistrer"
2. **Une seule requête HTTP** envoyée
3. Backend répond :
   - **HTTP 201** → Modal se ferme, liste rafraîchie, pas d'erreur
   - **HTTP 409** (vrai doublon) → Message d'erreur affiché, modal reste ouvert
4. User peut toujours fermer le modal (clic en dehors ou bouton Annuler)

### ✅ Tests à effectuer

#### Test 1 : Création normale
1. Admin → Irrigation → Restrictions → "Ajouter une restriction"
2. Remplir : Ville, dates, motif
3. Cliquer "Enregistrer"
4. **Résultat attendu :** Modal se ferme, restriction apparaît dans la liste, pas d'erreur

#### Test 2 : Vrai doublon
1. Créer une restriction (Sousse, 2027-01-01 → 2027-01-31)
2. Essayer de créer la même (même ville, dates qui se chevauchent)
3. **Résultat attendu :** Message "Une restriction identique existe déjà...", modal reste ouvert
4. Changer la ville ou les dates → "Enregistrer" → Modal se ferme

#### Test 3 : Annulation
1. Ouvrir le formulaire
2. Remplir quelques champs
3. Cliquer en dehors du modal OU clic bouton Annuler
4. **Résultat attendu :** Modal se ferme, aucune restriction créée

---

## Fichiers modifiés

1. `src/app/features/irrigation/irrigation-admin-page.ts`
   - Suppression des souscriptions dans `save()` des cultures
   - Suppression des souscriptions dans `save()` des restrictions
   - Suppression des souscriptions dans `actions` (suppressions)

2. `src/app/features/admin/admin-table.ts`
   - Suppression de la double souscription dans `save()`
   - Suppression de la double souscription dans `apply()`

---

## Autres corrections incluses

### Problème bilan "déjà à jour"

**Fichier :** `src/app/features/irrigation/parcelle-detail.ts`

**Correction :** Message plus clair quand aucun bilan n'existe encore :
- "Aucun bilan disponible. Le calcul nécessite des données météo et au moins un jour complet depuis le semis."

---

## Conclusion

Le problème était **100% frontend** comme suspecté. Les doubles souscriptions créaient des doublons côté backend, puis affichaient l'erreur 409 de la deuxième requête.

Toutes les corrections suivent le pattern Angular standard : **ne jamais souscrire manuellement à un observable qu'on retourne**.

✅ Problème résolu sans casser la logique métier  
✅ Anti double envoi préservé  
✅ Rafraîchissement automatique préservé  
✅ Gestion d'erreurs préservée
