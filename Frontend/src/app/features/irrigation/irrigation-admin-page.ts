import { Component, computed, inject, signal } from '@angular/core';
import { map } from 'rxjs';
import { IrrigationApi } from './data/irrigation-api';
import { AdminTable, AdminTableConfig, Cell, columns, removeAction } from '../admin/admin-table';
import { remoteContent } from '../../shared/data/remote-content';
import { ContentState } from '../../shared/ui/content-state';

@Component({
  imports: [AdminTable, ContentState],
  template: `
    <h1 class="page-title">Administration · Irrigation</h1>
    <div class="section-stack">
      <!-- Cultures -->
      <app-admin-table [config]="culturesConfig()" />

      <!-- Restrictions -->
      <app-admin-table [config]="restrictionsConfig()" />

      <!-- Statistiques -->
      <div class="card">
        <h2>Statistiques</h2>
        <app-content-state
          [status]="statsState().status"
          (retry)="statsContent.retry()"
        >
          @if (statsState().status === 'success') {
            <div class="chart-grid">
              <div class="card">
                <p class="muted">Parcelles actives</p>
                <p style="font-size: 2rem; font-weight: bold;">{{ statsState().value?.parcellesActives ?? 0 }}</p>
              </div>
              <div class="card">
                <p class="muted">Villes concernées</p>
                <p style="font-size: 2rem; font-weight: bold;">{{ statsState().value?.villesConcernees ?? 0 }}</p>
              </div>
              <div class="card">
                <p class="muted">Parcelles sous le seuil</p>
                <p style="font-size: 2rem; font-weight: bold; color: var(--error);">{{ statsState().value?.parcellesSousSeuil ?? 0 }}</p>
              </div>
            </div>
            <button class="button" type="button" [disabled]="calculating()" (click)="calculerTousBilans()">
              {{ calculating() ? 'Calcul en cours...' : 'Lancer le calcul des bilans de toutes les parcelles' }}
            </button>
            @if (calculResult()) {
              <p class="muted" style="margin-top: 1rem;">{{ calculResult() }}</p>
            }
          }
        </app-content-state>
      </div>
    </div>
  `,
})
export class IrrigationAdminPage {
  private readonly api = inject(IrrigationApi);
  protected readonly calculating = signal(false);
  protected readonly calculResult = signal<string | null>(null);

  // Statistiques
  protected readonly statsContent = remoteContent(signal(null), () => this.api.getStats());
  protected readonly statsState = this.statsContent.state;

  // Config Cultures
  protected readonly culturesConfig = computed<AdminTableConfig>(() => ({
    title: 'Cultures',
    createLabel: 'Ajouter une culture',
    editLabel: 'Modifier la culture',
    columns: columns(
      ['nom', 'Culture'],
      ['kcInitial', 'Kc initial'],
      ['kcMilieu', 'Kc milieu'],
      ['kcFin', 'Kc fin'],
      ['profondeurRacinesM', 'Profondeur racines (m)'],
    ),
    fields: [
      { key: 'nom', label: 'Nom de la culture' },
      { key: 'kcInitial', label: 'Kc initial', type: 'number', step: '0.01' },
      { key: 'kcMilieu', label: 'Kc milieu', type: 'number', step: '0.01' },
      { key: 'kcFin', label: 'Kc fin', type: 'number', step: '0.01' },
      { key: 'dureeInitialeJ', label: 'Durée initiale (j)', type: 'number' },
      { key: 'dureeDevJ', label: 'Durée développement (j)', type: 'number' },
      { key: 'dureeMilieuJ', label: 'Durée milieu (j)', type: 'number' },
      { key: 'dureeFinJ', label: 'Durée fin (j)', type: 'number' },
      { key: 'profondeurRacinesM', label: 'Profondeur racines (m)', type: 'number', step: '0.1' },
      { key: 'fractionStress', label: 'Fraction stress', type: 'number', step: '0.01' },
    ],
    load: () => this.api.getCultures().pipe(
      map((cultures) => cultures.map((c) => ({
        id: String(c.id),
        label: c.nom,
        cells: c as unknown as Record<string, Cell>,
      }))),
    ),
    save: (values, row) => {
      const culture = {
        nom: values['nom'],
        kcInitial: Number(values['kcInitial']),
        kcMilieu: Number(values['kcMilieu']),
        kcFin: Number(values['kcFin']),
        dureeInitialeJ: Number(values['dureeInitialeJ']),
        dureeDevJ: Number(values['dureeDevJ']),
        dureeMilieuJ: Number(values['dureeMilieuJ']),
        dureeFinJ: Number(values['dureeFinJ']),
        profondeurRacinesM: Number(values['profondeurRacinesM']),
        fractionStress: Number(values['fractionStress']),
      };
      return row ? this.api.updateCulture(Number(row.id), culture) : this.api.createCulture(culture);
    },
    actions: [removeAction('la culture', (row) => this.api.deleteCulture(Number(row.id)))],
  }));

  // Config Restrictions (simplifié)
  protected readonly restrictionsConfig = computed<AdminTableConfig>(() => ({
    title: 'Restrictions d\'irrigation',
    createLabel: 'Ajouter une restriction',
    editLabel: 'Modifier la restriction',
    columns: columns(
      ['villeId', 'Ville'],
      ['dateDebut', 'Début'],
      ['dateFin', 'Fin'],
      ['motif', 'Motif'],
      ['statut', 'Statut'],
    ),
    fields: [
      { key: 'villeId', label: 'Identifiant ville' },
      { key: 'dateDebut', label: 'Date début', type: 'date' },
      { key: 'dateFin', label: 'Date fin', type: 'date' },
      { key: 'motif', label: 'Motif' },
    ],
    load: () => this.api.getRestrictions().pipe(
      map((restrictions) => restrictions.map((r) => ({
        id: String(r.id),
        label: `${r.villeId} · ${r.motif}`,
        cells: r as unknown as Record<string, Cell>,
      }))),
    ),
    save: (values, row) => {
      const restriction = {
        villeId: values['villeId'],
        dateDebut: values['dateDebut'],
        dateFin: values['dateFin'],
        motif: values['motif'],
      };
      return row ? this.api.updateRestriction(Number(row.id), restriction) : this.api.createRestriction(restriction);
    },
    actions: [removeAction('la restriction', (row) => this.api.deleteRestriction(Number(row.id)))],
  }));

  protected calculerTousBilans(): void {
    this.calculating.set(true);
    this.calculResult.set(null);
    this.api.calculerTousBilans().subscribe({
      next: (result) => {
        this.calculating.set(false);
        this.calculResult.set(`${result.nbBilansCreated} bilans créés.`);
        this.statsContent.retry();
      },
      error: () => {
        this.calculating.set(false);
        this.calculResult.set('Échec du calcul.');
      },
    });
  }
}
