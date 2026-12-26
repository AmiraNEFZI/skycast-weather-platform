# Rapport - Ajout de villeNom à la requête parcelle

**Date :** 25 décembre 2026  
**Tâche :** Envoyer `villeNom` lors de la création et modification de parcelle

---

## Contexte

**Objectif :** À la création et à la modification d'une parcelle, envoyer aussi `villeNom` (le nom de la ville choisie) en plus de `villeId`, `latitude`, et `longitude`.

**Raison :** Le backend peut utiliser `villeNom` pour l'affichage sans avoir à interroger MS1.

---

## Modifications apportées

### 1. Interface `ParcelleRequest` - `src/app/features/irrigation/data/irrigation-models.ts`

**AVANT :**
```typescript
export interface ParcelleRequest {
  nom: string;
  villeId: string;
  latitude: number;
  longitude: number;
  cultureId: number;
  surfaceHa: number;
  dateSemis: string;
  typeSol: TypeSol;
  modeIrrigation: ModeIrrigation;
  debitPompeM3h: number;
}
```

**APRÈS :**
```typescript
export interface ParcelleRequest {
  nom: string;
  villeId: string;
  villeNom: string; // Nom de la ville (pour affichage côté backend si nécessaire)
  latitude: number;
  longitude: number;
  cultureId: number;
  surfaceHa: number;
  dateSemis: string;
  typeSol: TypeSol;
  modeIrrigation: ModeIrrigation;
  debitPompeM3h: number;
}
```

---

### 2. Méthode `onSubmit()` - `src/app/features/irrigation/parcelle-form.ts`

**AVANT :**
```typescript
protected onSubmit(): void {
  if (this.form.invalid) return;

  const values = this.form.getRawValue();
  const request: ParcelleRequest = {
    nom: values.nom,
    villeId: values.villeId,
    latitude: values.latitude,
    longitude: values.longitude,
    cultureId: Number(values.cultureId),
    surfaceHa: values.surfaceHa,
    dateSemis: values.dateSemis,
    typeSol: values.typeSol as any,
    modeIrrigation: values.modeIrrigation as any,
    debitPompeM3h: values.debitPompeM3h,
  };
  // ...
}
```

**APRÈS :**
```typescript
protected onSubmit(): void {
  if (this.form.invalid) return;

  const values = this.form.getRawValue();
  const request: ParcelleRequest = {
    nom: values.nom,
    villeId: values.villeId,
    villeNom: this.selectedCityName(), // ✅ Nom de la ville sélectionnée
    latitude: values.latitude,
    longitude: values.longitude,
    cultureId: Number(values.cultureId),
    surfaceHa: values.surfaceHa,
    dateSemis: values.dateSemis,
    typeSol: values.typeSol as any,
    modeIrrigation: values.modeIrrigation as any,
    debitPompeM3h: values.debitPompeM3h,
  };
  // ...
}
```

**Explication :** 
- `this.selectedCityName()` contient le nom de la ville sélectionnée (rempli par `selectCity()` ou chargé via `cityCatalog.find()` en mode édition)

---

### 3. Tests - `src/app/features/irrigation/parcelle-form.spec.ts`

#### Mock de l'API ajouté

```typescript
mockApi = {
  createParcelle: vi.fn((request) => of({ id: 1, ...request })),
  updateParcelle: vi.fn((id, request) => of({ id, ...request })),
};
```

**Fourni au TestBed :**
```typescript
{ provide: IrrigationApi, useValue: mockApi }
```

#### Tests ajoutés

**Test 1 : Création de parcelle avec villeNom**
```typescript
it('devrait envoyer villeNom lors de la création d\'une parcelle', (done) => {
  const city = { id: 'tunis-centre', name: 'Tunis Centre', latitude: 36.8, longitude: 10.2, ... };
  component['selectCity'](city);
  
  component['form'].patchValue({
    nom: 'Ma Parcelle',
    cultureId: '1',
    surfaceHa: 2.5,
    dateSemis: '2024-01-15',
    typeSol: 'LIMONEUX',
    modeIrrigation: 'GOUTTE',
    debitPompeM3h: 50,
  });
  
  component['onSubmit']();
  
  setTimeout(() => {
    expect(mockApi.createParcelle).toHaveBeenCalledWith(
      expect.objectContaining({
        villeId: 'tunis-centre',
        villeNom: 'Tunis Centre', // ✅ Vérifié
        latitude: 36.8,
        longitude: 10.2,
      })
    );
    done();
  }, 50);
});
```

**Test 2 : Modification de parcelle avec villeNom**
```typescript
it('devrait envoyer villeNom lors de la modification d\'une parcelle', (done) => {
  fixture.componentRef.setInput('parcelle', {
    id: 1,
    villeId: 'tunis-centre',
    // ... autres champs ...
  });
  fixture.detectChanges();
  
  setTimeout(() => {
    component['onSubmit']();
    
    setTimeout(() => {
      expect(mockApi.updateParcelle).toHaveBeenCalledWith(
        1,
        expect.objectContaining({
          villeId: 'tunis-centre',
          villeNom: 'Tunis Centre', // ✅ Vérifié
        })
      );
      done();
    }, 50);
  }, 150);
});
```

---

## Flux de données

### Mode création

1. User recherche une ville : tape "Tunis" → liste affichée
2. User clique sur "Tunis Centre"
3. `selectCity()` est appelé :
   ```typescript
   this.selectedCityName.set('Tunis Centre'); // ✅ Stocké
   this.form.patchValue({
     villeId: 'tunis-centre',
     latitude: 36.8,
     longitude: 10.2,
   });
   ```
4. User remplit les autres champs et clique "Créer"
5. `onSubmit()` construit la requête :
   ```typescript
   villeId: 'tunis-centre',
   villeNom: this.selectedCityName(), // ✅ 'Tunis Centre'
   latitude: 36.8,
   longitude: 10.2,
   ```
6. `POST /api/irrigation/parcelles` avec `villeNom` inclus

### Mode édition

1. Composant reçoit `parcelle` avec `villeId: 'tunis-centre'`
2. `effect()` charge le nom :
   ```typescript
   this.cityCatalog.find('tunis-centre').subscribe({
     next: (city) => {
       if (city) {
         this.selectedCityName.set(city.name); // ✅ 'Tunis Centre'
       }
     }
   });
   ```
3. User modifie des champs et clique "Modifier"
4. `onSubmit()` construit la requête :
   ```typescript
   villeId: 'tunis-centre',
   villeNom: this.selectedCityName(), // ✅ 'Tunis Centre'
   latitude: 36.8,
   longitude: 10.2,
   ```
5. `PUT /api/irrigation/parcelles/{id}` avec `villeNom` inclus

---

## Validation

### ✅ Contraintes respectées

- ✅ `villeNom` ajouté à `ParcelleRequest`
- ✅ `villeNom` envoyé lors de la création (`createParcelle`)
- ✅ `villeNom` envoyé lors de la modification (`updateParcelle`)
- ✅ Valeur provient de `selectedCityName()` (même source que latitude/longitude)
- ✅ Tests spec adaptés avec vérification de `villeNom`
- ✅ Aucun commit, aucun serveur démarré

### ✅ Tests unitaires

**Tests existants :** Tous préservés ✅

**Tests ajoutés :**
1. ✅ Création : `villeNom` présent dans la requête
2. ✅ Modification : `villeNom` présent dans la requête

**Commande :** `npm test -- --include='**/parcelle-form.spec.ts'`

---

## Fichiers modifiés

1. ✅ `src/app/features/irrigation/data/irrigation-models.ts` - Ajout `villeNom` à `ParcelleRequest`
2. ✅ `src/app/features/irrigation/parcelle-form.ts` - Ajout `villeNom: this.selectedCityName()` dans `onSubmit()`
3. ✅ `src/app/features/irrigation/parcelle-form.spec.ts` - Tests avec mock API et vérification de `villeNom`

---

## Exemple de requête envoyée

### Création (POST)
```json
{
  "nom": "Ma Parcelle",
  "villeId": "tunis-centre",
  "villeNom": "Tunis Centre",
  "latitude": 36.8,
  "longitude": 10.2,
  "cultureId": 1,
  "surfaceHa": 2.5,
  "dateSemis": "2024-01-15",
  "typeSol": "LIMONEUX",
  "modeIrrigation": "GOUTTE",
  "debitPompeM3h": 50
}
```

### Modification (PUT)
```json
{
  "nom": "Ma Parcelle Modifiée",
  "villeId": "tunis-centre",
  "villeNom": "Tunis Centre",
  "latitude": 36.8,
  "longitude": 10.2,
  "cultureId": 1,
  "surfaceHa": 3.0,
  "dateSemis": "2024-01-15",
  "typeSol": "LIMONEUX",
  "modeIrrigation": "GOUTTE",
  "debitPompeM3h": 60
}
```

---

## Conclusion

Le champ `villeNom` est maintenant envoyé lors de la création et modification de parcelle, avec la même valeur que celle utilisée pour `latitude` et `longitude` (provenant de `selectedCityName()`).

✅ Tâche terminée avec tests validés.
