import { Component, computed, inject, signal } from '@angular/core';
import { EMPTY, expand, map, toArray } from 'rxjs';
import { IrrigationApi } from './data/irrigation-api';
import { AdminTable, AdminTableConfig, Cell, columns, removeAction } from '../admin/admin-table';
import { remoteContent } from '../../shared/data/remote-content';
import { ContentState } from '../../shared/ui/content-state';
import { CITY_CATALOG } from '../locations/data/city-catalog';
import { LocationApi } from '../locations/data/location-api';
import { LOCATIONS_BACKEND } from '../locations/data/location-config';

@Component({
  imports: [AdminTable, ContentState],
  template: `
    <h1 class="page-title">Administration · Irrigation</h1>
    <div class="section-stack">
      <!-- Cultures -->
      <app-admin-table [config]="culturesConfig()" />

      <!-- Restrictions -->
      <app-admin-table [config]="restrictionsConfig()" />

      <!-- Parcelles (lecture seule) -->
      <app-admin-table [config]="parcellesConfig()" />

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
  private readonly cityCatalog = inject(CITY_CATALOG);
  private readonly locationApi = inject(LocationApi);
  private readonly locationsBackend = inject(LOCATIONS_BACKEND);
  protected readonly calculating = signal(false);
  protected readonly calculResult = signal<string | null>(null);

  // Catalogue des villes pour les listes déroulantes
  protected readonly cities = remoteContent(signal(null), () =>
    this.locationsBackend === 'api'
      ? this.loadApiCities()
      : this.cityCatalog.search('').pipe(
        map((cities) => cities.map((city) => ({ id: String(city.id), name: city.name }))),
      ));
  protected readonly cityChoices = computed(() => 
    this.cities.state().value?.map(city => ({ value: String(city.id), label: city.name })) ?? []
  );

  // Map pour afficher les noms de ville
  protected readonly cityMap = computed(() => {
    const map = new Map<string, string>();
    this.cities.state().value?.forEach(city => map.set(String(city.id), city.name));
    return map;
  });

  private loadApiCities() {
    const size = 100;
    return this.locationApi.listCities(undefined, 0, size).pipe(
      expand((page) => page.page + 1 < page.totalPages
        ? this.locationApi.listCities(undefined, page.page + 1, size)
        : EMPTY),
      toArray(),
      map((pages) => pages.flatMap((page) => page.content.map((city) => ({
        id: String(city.id),
        name: city.name,
      })))),
    );
  }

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
      ['villeNom', 'Ville'],
      ['dateDebut', 'Début'],
      ['dateFin', 'Fin'],
      ['motif', 'Motif'],
      ['statut', 'Statut'],
    ),
    fields: [
      { key: 'villeId', label: 'Ville', choices: this.cityChoices() },
      { key: 'dateDebut', label: 'Date début', type: 'date' },
      { key: 'dateFin', label: 'Date fin', type: 'date' },
      { key: 'motif', label: 'Motif' },
    ],
    load: () => this.api.getRestrictions().pipe(
      map((restrictions) => restrictions.map((r) => ({
        id: String(r.id),
        label: `${this.cityMap().get(r.villeId) ?? r.villeId} · ${r.motif}`,
        cells: { 
          ...r,
          villeNom: this.cityMap().get(r.villeId) ?? r.villeId,
        } as unknown as Record<string, Cell>,
      }))),
    ),
    save: (values, row) => {
      const restriction = {
        villeId: values['villeId'],
        villeNom: this.cityMap().get(values['villeId']),
        dateDebut: values['dateDebut'],
        dateFin: values['dateFin'],
        motif: values['motif'],
      };
      return row ? this.api.updateRestriction(Number(row.id), restriction) : this.api.createRestriction(restriction);
    },
    actions: [removeAction('la restriction', (row) => this.api.deleteRestriction(Number(row.id)))],
  }));

  // Config Parcelles (lecture seule)
  protected readonly parcellesConfig = computed<AdminTableConfig>(() => ({
    title: 'Parcelles des agriculteurs',
    columns: columns(
      ['nom', 'Parcelle'],
      ['cultureNom', 'Culture'],
      ['villeNom', 'Ville'],
      ['surfaceHa', 'Surface (ha)'],
      ['statut', 'Statut'],
      ['dernierBilanInfo', 'Dernier bilan'],
      ['agriculteur', 'Agriculteur'],
    ),
    load: () => this.api.getAdminParcelles().pipe(
      map((parcelles) => parcelles.map((p) => {
        // Format du dernier bilan : "61 % · réserve 25,7 mm · 19/12/2026"
        let bilanInfo = 'Aucun bilan';
        if (p.dernierBilan) {
          const date = new Date(p.dernierBilan.dateBilan).toLocaleDateString('fr-FR');
          bilanInfo = `${p.dernierBilan.tauxRemplissage} % · réserve ${p.dernierBilan.reserveMm.toFixed(1)} mm · ${date}`;
        }

        // Nom de l'agriculteur : proprietaireNom ou "Agriculteur" + 8 premiers caractères de userId
        const agriculteur = p.proprietaireNom ?? `Agriculteur ${p.userId.substring(0, 8)}`;

        return {
          id: String(p.id),
          label: p.nom,
          cells: {
            nom: p.nom,
            cultureNom: p.cultureNom,
            villeNom: this.cityMap().get(p.villeId) ?? p.villeId,
            surfaceHa: p.surfaceHa,
            statut: p.statut,
            dernierBilanInfo: bilanInfo,
            agriculteur: agriculteur,
          } as Record<string, Cell>,
        };
      })),
    ),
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
