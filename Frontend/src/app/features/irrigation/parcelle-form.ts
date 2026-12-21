import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { IrrigationApi } from './data/irrigation-api';
import { Culture, Parcelle, ParcelleRequest } from './data/irrigation-models';
import { FormAction } from '../../shared/ui/form-action';
import { CITY_CATALOG } from '../locations/data/city-catalog';
import { remoteContent } from '../../shared/data/remote-content';

@Component({
  selector: 'app-parcelle-form',
  imports: [ReactiveFormsModule],
  template: `
    <form [formGroup]="form" (ngSubmit)="onSubmit()" class="section-stack">
      <label>
        Nom de la parcelle
        <input class="field" formControlName="nom" type="text" required maxlength="100" />
      </label>

      <label>
        Ville
        <select class="field" formControlName="villeId" required (change)="onCityChange()">
          <option value="">Choisir une ville…</option>
          @for (city of cities(); track city.id) {
            <option [value]="city.id">{{ city.name }}</option>
          }
        </select>
      </label>

      <label>
        Culture
        <select class="field" formControlName="cultureId" required>
          <option value="">Choisir une culture…</option>
          @for (culture of cultures(); track culture.id) {
            <option [value]="culture.id">{{ culture.nom }}</option>
          }
        </select>
      </label>

      <label>
        Surface (ha)
        <input class="field" formControlName="surfaceHa" type="number" step="0.01" min="0.01" required />
      </label>

      <label>
        Date de semis
        <input class="field" formControlName="dateSemis" type="date" [max]="today" required />
        @if (form.controls.dateSemis.invalid && form.controls.dateSemis.touched) {
          <span class="error-text">La date de semis ne peut pas être dans le futur</span>
        }
      </label>

      <label>
        Type de sol
        <select class="field" formControlName="typeSol" required>
          <option value="">Choisir…</option>
          <option value="SABLEUX">Sableux</option>
          <option value="LIMONEUX">Limoneux</option>
          <option value="ARGILEUX">Argileux</option>
        </select>
      </label>

      <label>
        Mode d'irrigation
        <select class="field" formControlName="modeIrrigation" required>
          <option value="">Choisir…</option>
          <option value="GOUTTE">Goutte à goutte</option>
          <option value="ASPERSION">Aspersion</option>
          <option value="GRAVITAIRE">Gravitaire</option>
        </select>
      </label>

      <label>
        Débit de la pompe (m³/h)
        <input class="field" formControlName="debitPompeM3h" type="number" step="0.1" min="1" max="500" required />
      </label>

      @if (saveAction.error()) {
        <p role="alert" class="error-text">{{ saveAction.error() }}</p>
      }

      <div class="form-buttons">
        <button type="submit" class="button" [disabled]="form.invalid || saveAction.busy()">
          {{ editMode() ? 'Modifier' : 'Créer' }}
        </button>
        <button type="button" class="button button-secondary" (click)="cancel.emit()" [disabled]="saveAction.busy()">
          Annuler
        </button>
      </div>
    </form>
  `,
  styles: `
    .form-buttons {
      display: flex;
      gap: 0.5rem;
      margin-top: 1rem;
    }
  `,
})
export class ParcelleForm {
  readonly parcelle = input<Parcelle | null>(null);
  readonly cultures = input.required<Culture[]>();
  readonly saved = output<Parcelle>();
  readonly cancel = output<void>();

  private readonly api = inject(IrrigationApi);
  private readonly cityCatalog = inject(CITY_CATALOG);
  
  protected readonly saveAction = new FormAction();
  protected readonly today = new Date().toISOString().split('T')[0];
  protected readonly editMode = computed(() => this.parcelle() !== null);

  // Chargement des villes
  private readonly citiesContent = remoteContent(signal(null), () => this.cityCatalog.search(''));
  protected readonly cities = computed(() => this.citiesContent.state().value ?? []);

  protected readonly form = new FormGroup({
    nom: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(100)] }),
    villeId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    latitude: new FormControl(0, { nonNullable: true, validators: [Validators.required] }),
    longitude: new FormControl(0, { nonNullable: true, validators: [Validators.required] }),
    cultureId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    surfaceHa: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0.01)] }),
    dateSemis: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    typeSol: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    modeIrrigation: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    debitPompeM3h: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(1), Validators.max(500)] }),
  });

  constructor() {
    // Pré-remplir le formulaire si on édite une parcelle existante
    effect(() => {
      const p = this.parcelle();
      if (p) {
        this.form.patchValue({
          nom: p.nom,
          villeId: p.villeId,
          latitude: p.latitude,
          longitude: p.longitude,
          cultureId: String(p.cultureId),
          surfaceHa: p.surfaceHa,
          dateSemis: p.dateSemis,
          typeSol: p.typeSol,
          modeIrrigation: p.modeIrrigation,
          debitPompeM3h: p.debitPompeM3h,
        });
      }
    });

    // Validation personnalisée de la date
    this.form.controls.dateSemis.addValidators((control) => {
      const value = control.value;
      if (value && value > this.today) {
        return { futureDate: true };
      }
      return null;
    });
  }

  protected onCityChange(): void {
    const villeId = this.form.controls.villeId.value;
    const city = this.cities().find(c => c.id === villeId);
    if (city) {
      this.form.patchValue({
        latitude: city.latitude,
        longitude: city.longitude,
      });
    }
  }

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

    const p = this.parcelle();
    const observable = p
      ? this.api.updateParcelle(p.id, request)
      : this.api.createParcelle(request);

    this.saveAction.run(observable, (result) => {
      this.form.reset();
      this.saved.emit(result);
    });
  }
}
