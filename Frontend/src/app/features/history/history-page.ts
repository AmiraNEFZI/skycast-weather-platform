import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { map, of } from 'rxjs';
import { KeycloakService } from '../../core/auth/keycloak-service';
import { AUTH_MODE } from '../../core/config/api-config';
import { SESSION } from '../../core/session/session-provider';
import { remoteContent } from '../../shared/data/remote-content';
import { ContentState } from '../../shared/ui/content-state';
import { FormAction } from '../../shared/ui/form-action';
import { Modal } from '../../shared/ui/modal';
import { Reading } from '../../shared/ui/reading';
import { SeriesChart } from '../../shared/ui/series-chart';
import { ActiveCityStore } from '../locations/data/active-city-store';
import { HistoryApi } from './data/history-api';
import {
  ComparisonPeriods,
  defaultComparison,
  defaultHistoryPeriod,
  evolutionLabel,
  formatNumberInput,
  formatShortDate,
  granularityLabels,
  HistoryPeriod,
  nullOnMissingHistory,
  nullOnNotFound,
  parseOptionalNumber,
  periodForPreset,
  PeriodPreset,
  sourceLabels,
  statusLabels,
  toIsoDate,
} from './data/history-format';
import type {
  Granularite,
  ImportResponse,
  JourRecord,
  ObservationDto,
  ObservationRequest,
  SourceDonnees,
} from './data/history-models';

type HistoryTab = 'overview' | 'climate' | 'compare' | 'observations' | 'admin';

interface TabItem {
  readonly id: HistoryTab;
  readonly label: string;
}

const userTabs: readonly TabItem[] = [
  { id: 'overview', label: 'Vue d’ensemble' },
  { id: 'climate', label: 'Climat & records' },
  { id: 'compare', label: 'Comparaison' },
  { id: 'observations', label: 'Observations' },
];
const adminTab: TabItem = { id: 'admin', label: 'Administration' };
const sources: readonly SourceDonnees[] = ['MANUEL', 'OPEN_METEO', 'MS3'];
const granularities: readonly Granularite[] = ['DAY', 'WEEK', 'MONTH'];

@Component({
  selector: 'app-history-page',
  imports: [ContentState, DatePipe, DecimalPipe, Modal, ReactiveFormsModule, Reading, SeriesChart],
  template: `
    <h1 class="page-title">Historique & climat
      @if (session().role !== 'visitor') {
        @if (active.city(); as city) { <span> · {{ city.name }}</span> }
      }
    </h1>

    @if (session().role === 'visitor') {
      <section class="card intro-card">
        <h2>Explorez le climat passé de vos villes</h2>
        <p class="muted">
          Retrouvez les observations quotidiennes, l’évolution des températures et des pluies,
          les normales saisonnières, les records et les indicateurs agro-climatiques de la ville active.
        </p>
        <ul class="intro-list">
          <li><strong>Statistiques & évolution</strong><span class="muted">Par jour, semaine ou mois</span></li>
          <li><strong>Normales & records</strong><span class="muted">Climatologie sur plusieurs années</span></li>
          <li><strong>Indicateurs agricoles</strong><span class="muted">Jours chauds, gel, sécheresse, GDD</span></li>
          <li><strong>Export & comparaison</strong><span class="muted">CSV et historique vs météo actuelle</span></li>
        </ul>
        @if (authMode === 'keycloak') {
          <button type="button" class="button" (click)="keycloak.login()">Se connecter pour voir l’historique</button>
        } @else {
          <p class="muted">En mode démo, sélectionnez un profil utilisateur dans Compte.</p>
        }
      </section>
    } @else {
      <app-content-state [status]="active.state().status" errorMessage="La ville active est indisponible."
        (retry)="active.retry()">
        @if (active.city(); as city) {
          <div class="section-stack">
            <section class="card period-card" aria-label="Période d’analyse">
              <div class="period-controls">
                <label>Du
                  <input class="field" type="date" [max]="today" [value]="draftFrom()" (change)="setDraftFrom($event)" />
                </label>
                <label>Au
                  <input class="field" type="date" [max]="today" [value]="draftTo()" (change)="setDraftTo($event)" />
                </label>
                <button class="button" type="button" (click)="applyPeriod()">Afficher</button>
              </div>
              <div class="period-presets" role="group" aria-label="Périodes rapides">
                <button type="button" class="button button-secondary" (click)="usePreset('30d')">30 jours</button>
                <button type="button" class="button button-secondary" (click)="usePreset('1y')">1 an</button>
                <button type="button" class="button button-secondary" (click)="usePreset('5y')">5 ans</button>
              </div>
              @if (periodError()) { <p class="error-text period-error" role="alert">{{ periodError() }}</p> }
            </section>

            @if (effectiveTab() === 'overview' && stats.state().status === 'empty') {
              <section class="card empty-history">
                <div>
                  <h2>Aucune donnée historique pour {{ city.name }}</h2>
                  <p class="muted">
                    @if (isAdmin()) {
                      Importez une période depuis Open-Meteo pour remplir les statistiques, le climat et les comparaisons.
                    } @else {
                      Un administrateur doit importer ou saisir des observations pour cette ville avant de pouvoir afficher l’historique.
                    }
                  </p>
                </div>
                @if (isAdmin()) {
                  <button type="button" class="button" (click)="tab.set('admin')">Ouvrir l’administration</button>
                }
              </section>
            }

            <div class="history-tabs" role="tablist" aria-label="Sections de l’historique">
              @for (item of visibleTabs(); track item.id) {
                <button type="button" role="tab" class="tab-button" [class.active]="effectiveTab() === item.id"
                  [attr.aria-selected]="effectiveTab() === item.id" (click)="tab.set(item.id)">{{ item.label }}</button>
              }
            </div>

            @switch (effectiveTab()) {
              @case ('overview') {
                <div role="tabpanel" class="section-stack">
                  <section class="section-stack">
                    <div class="heading-row">
                      <h2>Chiffres clés</h2>
                      <span class="muted">{{ displayDate(period().from) }} – {{ displayDate(period().to) }}</span>
                    </div>
                    <app-content-state [status]="stats.state().status" loadingMessage="Chargement des statistiques…"
                      emptyMessage="Aucune observation sur cette période. Essayez une autre période ou importez des données."
                      errorMessage="Les statistiques sont indisponibles." (retry)="stats.retry()">
                      @if (stats.state().value; as value) {
                        <dl class="metric-grid">
                          <div class="card metric"><dt>Observations</dt><dd>{{ value.nbObservations }}</dd></div>
                          <div class="card metric"><dt>Température moyenne</dt><dd>{{ value.tempMoyenne | reading:'°C' }}</dd></div>
                          <div class="card metric"><dt>Minimale absolue</dt>
                            <dd>{{ value.tempMinAbsolue | reading:'°C' }}
                              @if (value.jourPlusFroid; as day) { <small class="metric-note">le {{ displayDate(day.date) }}</small> }
                            </dd>
                          </div>
                          <div class="card metric"><dt>Maximale absolue</dt>
                            <dd>{{ value.tempMaxAbsolue | reading:'°C' }}
                              @if (value.jourPlusChaud; as day) { <small class="metric-note">le {{ displayDate(day.date) }}</small> }
                            </dd>
                          </div>
                          <div class="card metric"><dt>Précipitations totales</dt><dd>{{ value.totalPluieMm | reading:'mm' }}</dd></div>
                          <div class="card metric"><dt>Jours de pluie</dt><dd>{{ value.nbJoursPluie ?? 0 }}</dd></div>
                          <div class="card metric"><dt>Vent maximal</dt><dd>{{ value.ventMaxAbsolu | reading:'km/h' }}</dd></div>
                          <div class="card metric"><dt>Écart type température</dt><dd>{{ value.ecartTypeTemp | reading:'°C' }}</dd></div>
                        </dl>
                      }
                    </app-content-state>
                  </section>

                  <section class="section-stack">
                    <div class="heading-row">
                      <h2>Évolution sur la période</h2>
                      <fieldset class="granularity-picker">
                        <legend class="visually-hidden">Granularité</legend>
                        @for (item of granularities; track item) {
                          <label><input type="radio" name="granularity" [checked]="granularity() === item"
                            (change)="granularity.set(item)" /> {{ granularityLabels[item] }}</label>
                        }
                      </fieldset>
                    </div>
                    <app-content-state [status]="evolution.state().status" loadingMessage="Chargement de l’évolution…"
                      emptyMessage="Aucune évolution disponible sur cette période."
                      errorMessage="L’évolution climatique est indisponible." (retry)="evolution.retry()">
                      @if (evolution.state().value; as value) {
                        <div class="chart-grid">
                          <app-series-chart heading="Température moyenne" unit="°C" labelHeading="Période"
                            [points]="evolutionTemperature()" />
                          <app-series-chart heading="Précipitations" unit="mm" labelHeading="Période" variant="bars"
                            [points]="evolutionRain()" />
                          <app-series-chart heading="Vent maximal moyen" unit="km/h" labelHeading="Période"
                            [points]="evolutionWind()" />
                        </div>
                        <details class="card evolution-details">
                          <summary>Voir le détail par période ({{ value.serie.length }})</summary>
                          <div class="table-scroll">
                            <table>
                              <thead><tr><th>Période</th><th>Temp. moy.</th><th>Pluie</th><th>Vent moy.</th><th>Observations</th></tr></thead>
                              <tbody>
                                @for (point of value.serie; track point.label) {
                                  <tr>
                                    <td>{{ evolutionLabel(point, value.granularite) }}</td>
                                    <td>{{ point.tempMoyenne | reading:'°C' }}</td>
                                    <td>{{ point.precipitationTotale | reading:'mm' }}</td>
                                    <td>{{ point.ventMaxMoyen | reading:'km/h' }}</td>
                                    <td>{{ point.nbObservations }}</td>
                                  </tr>
                                }
                              </tbody>
                            </table>
                          </div>
                        </details>
                      }
                    </app-content-state>
                  </section>

                  @if (isAdmin()) {
                    <section class="card admin-quick">
                      <div>
                        <h2>Météo actuelle MS3</h2>
                        <p class="muted">Capturez le relevé actuel de {{ city.name }} comme observation du jour.</p>
                        @if (syncWrite.error()) { <p role="alert" class="error-text">{{ syncWrite.error() }}</p> }
                        @if (syncResult(); as obs) {
                          <p role="status" class="success-text">Observation du {{ displayDate(obs.dateObservation) }} enregistrée
                            ({{ obs.tempMoy | reading:'°C' }}).</p>
                        }
                      </div>
                      <button type="button" class="button button-secondary" [disabled]="syncWrite.busy()"
                        (click)="syncCurrent()">{{ syncWrite.busy() ? 'Synchronisation…' : 'Capturer la météo actuelle' }}</button>
                    </section>
                  }
                </div>
              }

              @case ('climate') {
                <div role="tabpanel" class="section-stack">
                  <section class="section-stack">
                    <h2>Normales mensuelles</h2>
                    <app-content-state [status]="normals.state().status" loadingMessage="Chargement des normales…"
                      emptyMessage="Pas assez de données pour calculer les normales sur cette période."
                      errorMessage="Les normales climatiques sont indisponibles." (retry)="normals.retry()">
                      @if (normals.state().value; as value) {
                        <div class="summary-strip">
                          <span class="badge">{{ value.nbAnnees }} année(s)</span>
                          <span class="badge">{{ value.nbObservations }} observations</span>
                          @if (value.moisPlusChaud) { <span class="badge">Plus chaud : {{ value.moisPlusChaud }}</span> }
                          @if (value.moisPlusFroid) { <span class="badge">Plus froid : {{ value.moisPlusFroid }}</span> }
                          @if (value.moisPlusPluvieux) { <span class="badge">Plus pluvieux : {{ value.moisPlusPluvieux }}</span> }
                          @if (value.moisPlusSec) { <span class="badge">Plus sec : {{ value.moisPlusSec }}</span> }
                        </div>
                        <div class="chart-grid">
                          <app-series-chart heading="Température moyenne mensuelle" unit="°C" labelHeading="Mois"
                            [points]="normalsTemperature()" />
                          <app-series-chart heading="Précipitations moyennes" unit="mm" labelHeading="Mois" variant="bars"
                            [points]="normalsRain()" />
                        </div>
                        <div class="card table-scroll">
                          <table>
                            <thead>
                              <tr>
                                <th>Mois</th><th>T min</th><th>T moy.</th><th>T max</th><th>Pluie moy.</th>
                                <th>Jours pluie</th><th>Vent moy.</th><th>Humidité</th>
                              </tr>
                            </thead>
                            <tbody>
                              @for (month of value.mois; track month.mois) {
                                <tr>
                                  <td>{{ month.libelle }}</td>
                                  <td>{{ month.tempMinMoyenne | reading:'°C' }}</td>
                                  <td>{{ month.tempMoyenne | reading:'°C' }}</td>
                                  <td>{{ month.tempMaxMoyenne | reading:'°C' }}</td>
                                  <td>{{ month.precipitationMoyenneMm | reading:'mm' }}</td>
                                  <td>{{ month.nbJoursPluieMoyen | number:'1.0-1' }}</td>
                                  <td>{{ month.ventMaxMoyenKmh | reading:'km/h' }}</td>
                                  <td>{{ month.humiditeMoyennePct | reading:'%' }}</td>
                                </tr>
                              }
                            </tbody>
                          </table>
                        </div>
                      }
                    </app-content-state>
                  </section>

                  <section class="section-stack">
                    <h2>Records absolus</h2>
                    <app-content-state [status]="records.state().status" loadingMessage="Chargement des records…"
                      emptyMessage="Aucun record disponible pour cette ville."
                      errorMessage="Les records climatiques sont indisponibles." (retry)="records.retry()">
                      @if (records.state().value; as value) {
                        <p class="muted">Sur {{ value.nbObservations }} observations, du {{ displayDate(value.dateDebut) }}
                          au {{ displayDate(value.dateFin) }}.</p>
                        <dl class="metric-grid">
                          @for (card of recordCards(); track card.label) {
                            <div class="card metric">
                              <dt>{{ card.label }}</dt>
                              <dd>
                                @if (card.record; as record) {
                                  {{ record.valeur | reading:card.unit }}
                                  <small class="metric-note">{{ displayDate(record.date) }}</small>
                                } @else { Indisponible }
                              </dd>
                            </div>
                          }
                        </dl>
                      }
                    </app-content-state>
                  </section>

                  <section class="section-stack">
                    <h2>Indicateurs agro-climatiques</h2>
                    <app-content-state [status]="indicators.state().status" loadingMessage="Chargement des indicateurs…"
                      emptyMessage="Aucun indicateur disponible sur cette période."
                      errorMessage="Les indicateurs climatiques sont indisponibles." (retry)="indicators.retry()">
                      @if (indicators.state().value; as value) {
                        <p class="muted">{{ value.nbObservations }} observations analysées du {{ displayDate(value.dateDebut) }}
                          au {{ displayDate(value.dateFin) }}.</p>
                        <dl class="metric-grid compact">
                          @for (card of indicatorCards(); track card.label) {
                            <div class="card metric">
                              <dt>{{ card.label }}</dt>
                              <dd>{{ card.value }}<small class="metric-note">{{ card.hint }}</small></dd>
                            </div>
                          }
                        </dl>
                      }
                    </app-content-state>
                  </section>
                </div>
              }

              @case ('compare') {
                <div role="tabpanel" class="section-stack">
                  <section class="section-stack">
                    <h2>Historique vs météo actuelle</h2>
                    <app-content-state [status]="vsCurrent.state().status" loadingMessage="Comparaison avec la météo actuelle…"
                      emptyMessage="Aucune moyenne historique pour ce jour."
                      errorMessage="La comparaison avec la météo actuelle est indisponible." (retry)="vsCurrent.retry()">
                      @if (vsCurrent.state().value; as value) {
                        <div class="compare-grid">
                          <article class="card">
                            <h3>Normale historique</h3>
                            <p class="muted">{{ value.historique.description }}</p>
                            <p class="big-value">{{ value.historique.tempMoyenne | reading:'°C' }}</p>
                            <p class="muted">{{ value.historique.nbAnneesDisponibles }} année(s) de référence</p>
                          </article>
                          <article class="card">
                            <h3>Météo actuelle</h3>
                            @if (value.current.source) {
                              <p class="muted">{{ value.current.source }}</p>
                              <p class="big-value">{{ value.current.tempMoyenne | reading:'°C' }}</p>
                            } @else {
                              <p class="muted">{{ value.current.messageIndisponibilite ?? 'Météo actuelle indisponible.' }}</p>
                            }
                          </article>
                          <article class="card">
                            <h3>Écart</h3>
                            @if (value.ecart; as delta) {
                              <p class="big-value">{{ delta.ecartTempMoyenne | reading:'°C' }}</p>
                              <span class="badge">{{ delta.tendance }}</span>
                            } @else {
                              <p class="muted">Comparaison impossible.</p>
                            }
                          </article>
                        </div>
                        <p class="muted">{{ value.interpretation }}</p>
                      }
                    </app-content-state>
                    @if (isAdmin()) {
                      <div class="form-buttons">
                        <button type="button" class="button button-secondary" [disabled]="syncWrite.busy()"
                          (click)="syncCurrent()">{{ syncWrite.busy() ? 'Synchronisation…' : 'Capturer la météo actuelle (MS3)' }}</button>
                      </div>
                      @if (syncWrite.error()) { <p role="alert" class="error-text">{{ syncWrite.error() }}</p> }
                      @if (syncResult(); as obs) {
                        <p role="status" class="success-text">Observation du {{ displayDate(obs.dateObservation) }} enregistrée
                          ({{ obs.tempMoy | reading:'°C' }}).</p>
                      }
                    }
                  </section>

                  <section class="card section-stack">
                    <h2>Comparer deux périodes</h2>
                    <form class="compare-form" [formGroup]="compareForm" (ngSubmit)="compare()">
                      <div class="compare-fields">
                        <fieldset>
                          <legend>Période A</legend>
                          <label>Du <input class="field" type="date" formControlName="periodAFrom" [max]="today" /></label>
                          <label>Au <input class="field" type="date" formControlName="periodATo" [max]="today" /></label>
                        </fieldset>
                        <fieldset>
                          <legend>Période B</legend>
                          <label>Du <input class="field" type="date" formControlName="periodBFrom" [max]="today" /></label>
                          <label>Au <input class="field" type="date" formControlName="periodBTo" [max]="today" /></label>
                        </fieldset>
                      </div>
                      @if (compareError()) { <p role="alert" class="error-text">{{ compareError() }}</p> }
                      <button class="button" type="submit">Comparer</button>
                    </form>

                    @if (appliedComparison()) {
                      <app-content-state [status]="comparison.state().status" loadingMessage="Comparaison des périodes…"
                        emptyMessage="Données insuffisantes pour cette comparaison."
                        errorMessage="Impossible de comparer ces périodes (données insuffisantes ou dates invalides)."
                        (retry)="comparison.retry()">
                        @if (comparison.state().value; as value) {
                          <div class="compare-grid">
                            <article class="card">
                              <h3>Période A</h3>
                              <p class="muted">{{ displayDate(value.periodeA.dateDebut) }} – {{ displayDate(value.periodeA.dateFin) }}</p>
                              <p class="big-value">{{ value.periodeA.tempMoyenne | reading:'°C' }}</p>
                              <dl class="inline-stats">
                                <div><dt>Pluie totale</dt><dd>{{ value.periodeA.totalPluieMm | reading:'mm' }}</dd></div>
                                <div><dt>Vent moyen</dt><dd>{{ value.periodeA.ventMaxMoyen | reading:'km/h' }}</dd></div>
                                <div><dt>Observations</dt><dd>{{ value.periodeA.nbObservations }}</dd></div>
                              </dl>
                            </article>
                            <article class="card">
                              <h3>Période B</h3>
                              <p class="muted">{{ displayDate(value.periodeB.dateDebut) }} – {{ displayDate(value.periodeB.dateFin) }}</p>
                              <p class="big-value">{{ value.periodeB.tempMoyenne | reading:'°C' }}</p>
                              <dl class="inline-stats">
                                <div><dt>Pluie totale</dt><dd>{{ value.periodeB.totalPluieMm | reading:'mm' }}</dd></div>
                                <div><dt>Vent moyen</dt><dd>{{ value.periodeB.ventMaxMoyen | reading:'km/h' }}</dd></div>
                                <div><dt>Observations</dt><dd>{{ value.periodeB.nbObservations }}</dd></div>
                              </dl>
                            </article>
                          </div>
                          <div class="card">
                            <h3>{{ value.ecarts.interpretation ?? 'Écarts entre les périodes' }}</h3>
                            <dl class="inline-stats">
                              <div>
                                <dt>Écart de température (B − A)</dt>
                                <dd>{{ value.ecarts.ecartTempAbsolu | reading:'°C' }}
                                  @if (value.ecarts.ecartTempPourcent !== null) {
                                    <span class="muted">({{ value.ecarts.ecartTempPourcent | number:'1.0-1' }} %)</span>
                                  }
                                </dd>
                              </div>
                              <div>
                                <dt>Écart de pluie (B − A)</dt>
                                <dd>{{ value.ecarts.ecartPluieAbsolu | reading:'mm' }}
                                  @if (value.ecarts.ecartPluiePourcent !== null) {
                                    <span class="muted">({{ value.ecarts.ecartPluiePourcent | number:'1.0-1' }} %)</span>
                                  }
                                </dd>
                              </div>
                            </dl>
                          </div>
                        }
                      </app-content-state>
                    } @else {
                      <p class="muted">Choisissez deux périodes puis lancez la comparaison.</p>
                    }
                  </section>
                </div>
              }

              @case ('observations') {
                <div role="tabpanel" class="section-stack">
                  <section class="card section-stack">
                    <div class="heading-row">
                      <div>
                        <h2>Observations quotidiennes</h2>
                        <p class="muted">{{ displayDate(period().from) }} – {{ displayDate(period().to) }}</p>
                      </div>
                      <div class="form-buttons">
                        <button type="button" class="button button-secondary" [disabled]="exportAction.busy()"
                          (click)="exportCsv()">{{ exportAction.busy() ? 'Export…' : 'Exporter en CSV' }}</button>
                        @if (isAdmin()) {
                          <button #newObs type="button" class="button"
                            (click)="openObservation(observationModal, newObs)">Nouvelle observation</button>
                        }
                      </div>
                    </div>
                    @if (exportAction.error()) { <p class="error-text" role="alert">{{ exportAction.error() }}</p> }
                    @if (exportNotice()) { <p role="status" class="success-text">{{ exportNotice() }}</p> }
                    @if (observationsNotice()) { <p role="status" class="success-text">{{ observationsNotice() }}</p> }

                    <app-content-state [status]="observations.state().status" loadingMessage="Chargement des observations…"
                      emptyMessage="Aucune observation sur cette période."
                      errorMessage="Impossible de charger les observations." (retry)="observations.retry()">
                      @if (observations.state().value; as page) {
                        <div class="table-scroll">
                          <table>
                            <thead>
                              <tr>
                                <th>Date</th><th>Min</th><th>Moy.</th><th>Max</th><th>Pluie</th><th>Vent</th>
                                <th>Humidité</th><th>Source</th>
                                @if (isAdmin()) { <th>Actions</th> }
                              </tr>
                            </thead>
                            <tbody>
                              @for (obs of page.content; track obs.id) {
                                <tr>
                                  <td>{{ displayDate(obs.dateObservation) }}</td>
                                  <td>{{ obs.tempMin | reading:'°C' }}</td>
                                  <td>{{ obs.tempMoy | reading:'°C' }}</td>
                                  <td>{{ obs.tempMax | reading:'°C' }}</td>
                                  <td>{{ obs.precipitationMm | reading:'mm' }}</td>
                                  <td>{{ obs.ventMaxKmh | reading:'km/h' }}</td>
                                  <td>{{ obs.humiditePct | reading:'%' }}</td>
                                  <td><span class="badge">{{ sourceLabels[obs.source] }}</span></td>
                                  @if (isAdmin()) {
                                    <td>
                                      <div class="form-buttons">
                                        <button #editObs type="button" class="button button-secondary small"
                                          (click)="openObservation(observationModal, editObs, obs)">Modifier</button>
                                        <button #deleteObs type="button" class="button button-secondary small destructive"
                                          (click)="openDeleteObservation(deleteObservationModal, deleteObs, obs)">Supprimer</button>
                                      </div>
                                    </td>
                                  }
                                </tr>
                              }
                            </tbody>
                          </table>
                        </div>
                        @if (page.totalPages > 1) {
                          <div class="pagination">
                            <button type="button" class="button button-secondary" [disabled]="page.first"
                              (click)="previousPage()">Précédent</button>
                            <span>Page {{ page.number + 1 }} / {{ page.totalPages }} · {{ page.totalElements }} observations</span>
                            <button type="button" class="button button-secondary" [disabled]="page.last"
                              (click)="nextPage()">Suivant</button>
                          </div>
                        } @else {
                          <p class="muted">{{ page.totalElements }} observation(s)</p>
                        }
                      }
                    </app-content-state>
                  </section>

                  <app-modal #observationModal label="Observation météo" closeLabel="Annuler"
                    (closed)="observationEditingId.set(null)">
                    <form class="profile-form" [formGroup]="observationForm" (ngSubmit)="saveObservation(observationModal)">
                      <div class="form-grid">
                        <label>Date
                          <input class="field" type="date" formControlName="dateObservation" [max]="today" required />
                        </label>
                        <label>Source
                          <select class="field" formControlName="source">
                            @for (source of sources; track source) {
                              <option [value]="source">{{ sourceLabels[source] }}</option>
                            }
                          </select>
                        </label>
                        <label>Température min (°C)
                          <input class="field" type="number" step="0.1" formControlName="tempMin" />
                        </label>
                        <label>Température max (°C)
                          <input class="field" type="number" step="0.1" formControlName="tempMax" />
                        </label>
                        <label>Température moyenne (°C)
                          <input class="field" type="number" step="0.1" formControlName="tempMoy" />
                        </label>
                        <label>Précipitations (mm)
                          <input class="field" type="number" step="0.1" min="0" formControlName="precipitationMm" />
                        </label>
                        <label>Vent maximal (km/h)
                          <input class="field" type="number" step="0.1" min="0" formControlName="ventMaxKmh" />
                        </label>
                        <label>Humidité (%)
                          <input class="field" type="number" step="0.1" min="0" max="100" formControlName="humiditePct" />
                        </label>
                      </div>
                      @if (observationWrite.error()) { <p role="alert" class="error-text">{{ observationWrite.error() }}</p> }
                      <div class="dialog-actions">
                        <button type="button" class="button button-secondary" (click)="observationModal.close()">Annuler</button>
                        <button type="submit" class="button" [disabled]="observationWrite.busy()">
                          {{ observationWrite.busy() ? 'Enregistrement…' : 'Enregistrer' }}
                        </button>
                      </div>
                    </form>
                  </app-modal>

                  <app-modal #deleteObservationModal label="Supprimer l’observation" closeLabel="Annuler"
                    (closed)="pendingObservationDelete.set(null)">
                    @if (pendingObservationDelete(); as obs) {
                      <p>Supprimer l’observation du {{ displayDate(obs.dateObservation) }}
                        ({{ sourceLabels[obs.source] }}) ?</p>
                      @if (observationDelete.error()) { <p role="alert" class="error-text">{{ observationDelete.error() }}</p> }
                      <button type="button" class="button destructive" [disabled]="observationDelete.busy()"
                        (click)="confirmDeleteObservation(deleteObservationModal)">Confirmer la suppression</button>
                    }
                  </app-modal>
                </div>
              }

              @case ('admin') {
                <div role="tabpanel" class="section-stack">
                  <section class="card section-stack">
                    <h2>Importer depuis Open-Meteo</h2>
                    <p class="muted">
                      Importez l’historique quotidien de {{ city.name }}. Un import couvre au maximum 366 jours ;
                      les observations déjà présentes sont mises à jour.
                    </p>
                    <form class="compare-form" [formGroup]="importForm" (ngSubmit)="runImport()">
                      <div class="form-grid">
                        <label>Date de début
                          <input class="field" type="date" formControlName="dateDebut" [max]="today" required />
                        </label>
                        <label>Date de fin
                          <input class="field" type="date" formControlName="dateFin" [max]="today" required />
                        </label>
                      </div>
                      @if (importWrite.error()) { <p role="alert" class="error-text">{{ importWrite.error() }}</p> }
                      @if (importResult(); as result) {
                        <p role="status" class="success-text">{{ result.message }} ({{ result.nbLignesImportees }} ligne(s),
                          {{ statusLabels[result.statut] }}).</p>
                      }
                      <button type="submit" class="button" [disabled]="importWrite.busy()">
                        {{ importWrite.busy() ? 'Import en cours…' : 'Lancer l’import' }}
                      </button>
                    </form>
                  </section>

                  <section class="card section-stack">
                    <h2>Capturer la météo actuelle (MS3)</h2>
                    <p class="muted">
                      Crée ou met à jour l’observation du jour à partir de MS3. Une observation manuelle ou Open-Meteo
                      existante pour aujourd’hui n’est jamais écrasée.
                    </p>
                    <div class="form-buttons">
                      <button type="button" class="button" [disabled]="syncWrite.busy()" (click)="syncCurrent()">
                        {{ syncWrite.busy() ? 'Synchronisation…' : 'Capturer la météo actuelle' }}
                      </button>
                    </div>
                    @if (syncWrite.error()) { <p role="alert" class="error-text">{{ syncWrite.error() }}</p> }
                    @if (syncResult(); as obs) {
                      <p role="status" class="success-text">Observation du {{ displayDate(obs.dateObservation) }} enregistrée :
                        {{ obs.tempMoy | reading:'°C' }}, {{ obs.precipitationMm | reading:'mm' }}.</p>
                    }
                  </section>

                  <section class="card section-stack">
                    <h2>Journal des imports</h2>
                    <app-content-state [status]="imports.state().status" loadingMessage="Chargement du journal…"
                      emptyMessage="Aucun import enregistré pour cette ville."
                      errorMessage="Le journal des imports est indisponible." (retry)="imports.retry()">
                      @if (imports.state().value; as page) {
                        <div class="table-scroll">
                          <table>
                            <thead><tr><th>Date</th><th>Période</th><th>Lignes</th><th>Statut</th><th>Message</th></tr></thead>
                            <tbody>
                              @for (log of page.content; track log.id) {
                                <tr>
                                  <td>{{ log.createdAt ? (log.createdAt | date:'dd/MM/yyyy HH:mm') : '—' }}</td>
                                  <td>{{ displayDate(log.dateDebut) }} → {{ displayDate(log.dateFin) }}</td>
                                  <td>{{ log.nbLignes }}</td>
                                  <td>
                                    <span class="badge" [class.badge-error]="log.statut === 'FAILED'"
                                      [class.badge-success]="log.statut === 'SUCCESS'">{{ statusLabels[log.statut] }}</span>
                                  </td>
                                  <td class="wrap-cell">{{ log.message || '—' }}</td>
                                </tr>
                              }
                            </tbody>
                          </table>
                        </div>
                      }
                    </app-content-state>
                  </section>

                  <section class="card danger-zone section-stack">
                    <h2>Supprimer l’historique de {{ city.name }}</h2>
                    <p class="muted">Cette action supprime définitivement toutes les observations de cette ville. Elle est irréversible.</p>
                    <div class="form-buttons">
                      <button #deleteAllBtn type="button" class="button destructive" [disabled]="deleteAllWrite.busy()"
                        (click)="openDeleteAll(deleteHistoryModal, deleteAllBtn)">Supprimer tout l’historique</button>
                    </div>
                    @if (adminNotice()) { <p role="status" class="success-text">{{ adminNotice() }}</p> }
                  </section>

                  <app-modal #deleteHistoryModal label="Supprimer tout l’historique" closeLabel="Annuler"
                    (closed)="pendingDeleteAll.set(false)">
                    @if (pendingDeleteAll()) {
                      <p>Supprimer définitivement tout l’historique de {{ city.name }} ?</p>
                      @if (deleteAllWrite.error()) { <p role="alert" class="error-text">{{ deleteAllWrite.error() }}</p> }
                      <button type="button" class="button destructive" [disabled]="deleteAllWrite.busy()"
                        (click)="confirmDeleteAll(deleteHistoryModal)">Confirmer la suppression</button>
                    }
                  </app-modal>
                </div>
              }
            }
          </div>
        }
      </app-content-state>
    }
  `,
  styles: `
    .intro-card { border-left: 4px solid var(--accent); }
    .intro-card h2 { margin-bottom: .4rem; }
    .intro-card > p { margin: 0; max-width: 48rem; }
    .intro-list { list-style: none; padding: 0; margin: 1rem 0 1.25rem; display: grid; gap: .6rem;
      grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr)); }
    .intro-list li { display: grid; gap: .15rem; padding: .7rem .85rem; border: 1px solid var(--line);
      border-radius: .65rem; background: var(--background); }
    .intro-list span { font-size: .85rem; }
    .period-card { display: flex; flex-wrap: wrap; align-items: end; justify-content: space-between; gap: .75rem 1rem; }
    .period-controls { display: flex; flex-wrap: wrap; align-items: end; gap: .6rem; }
    .period-controls label, .form-grid label, .compare-form label { display: grid; gap: .25rem; font-size: .875rem; }
    .period-presets { display: flex; flex-wrap: wrap; gap: .4rem; }
    .period-error { flex-basis: 100%; margin: 0; }
    .empty-history { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: .75rem 1rem; }
    .empty-history h2 { margin-bottom: .2rem; }
    .empty-history p { margin: 0; }
    .history-tabs { display: flex; flex-wrap: wrap; gap: .4rem; }
    .tab-button { padding: .55rem .9rem; border: 1px solid var(--line); border-radius: 999px;
      background: var(--surface); color: var(--text); font-weight: 650; cursor: pointer; }
    .tab-button.active { background: var(--accent); border-color: var(--accent); color: var(--on-accent); }
    .metric-grid { display: grid; gap: .75rem; grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr)); margin: 0; }
    .metric-grid.compact { grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr)); }
    .metric { padding: .9rem 1rem; border-radius: .8rem; }
    .metric dt { color: var(--muted); font-size: .85rem; }
    .metric dd { margin: .2rem 0 0; font-size: 1.35rem; font-weight: 750; }
    .metric-note { display: block; margin-top: .15rem; color: var(--muted); font-size: .78rem; font-weight: 400; }
    .granularity-picker { display: flex; flex-wrap: wrap; gap: .75rem; margin: 0; padding: 0; border: 0; }
    .granularity-picker label { cursor: pointer; }
    .granularity-picker input { accent-color: var(--accent); }
    .evolution-details { margin-top: .25rem; }
    .evolution-details summary { cursor: pointer; color: var(--accent-text); font-weight: 600; }
    .evolution-details .table-scroll { margin-top: .75rem; max-height: 18rem; }
    .summary-strip { display: flex; flex-wrap: wrap; gap: .4rem; }
    .compare-grid { display: grid; gap: .75rem; grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr)); }
    .compare-grid h3, .compare-grid p { margin-top: 0; }
    .big-value { margin: .35rem 0; font-size: 2rem; font-weight: 750; }
    .compare-form { display: grid; gap: .75rem; }
    .compare-fields { display: grid; gap: .75rem; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); }
    .compare-fields fieldset { display: flex; flex-wrap: wrap; align-items: end; gap: .75rem;
      margin: 0; padding: .75rem; border: 1px solid var(--line); border-radius: .8rem; }
    .compare-fields legend { padding-inline: .35rem; font-weight: 650; }
    .inline-stats { display: flex; flex-wrap: wrap; gap: .75rem 1.5rem; margin: .75rem 0 0; }
    .inline-stats dt { color: var(--muted); font-size: .82rem; }
    .inline-stats dd { margin: .1rem 0 0; font-weight: 700; }
    .table-scroll { width: 100%; overflow: auto; }
    table { width: 100%; border-collapse: collapse; font-size: .9rem; }
    th, td { padding: .5rem .45rem; border-bottom: 1px solid var(--line); text-align: start; white-space: nowrap; }
    th { color: var(--muted); font-weight: 650; }
    .wrap-cell { min-width: 14rem; white-space: normal; }
    .pagination { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: .5rem; }
    .pagination span { color: var(--muted); }
    .form-grid { display: grid; gap: .75rem; grid-template-columns: repeat(auto-fit, minmax(11rem, 1fr)); }
    .small { padding: .35rem .55rem; font-size: .8rem; }
    .destructive:not(:disabled) { color: var(--danger); }
    .badge-success { color: var(--text); background: color-mix(in srgb, #4faa7b 24%, var(--surface)); }
    .badge-error { color: var(--danger); background: color-mix(in srgb, var(--danger) 15%, var(--surface)); }
    .success-text { color: var(--accent-text); }
    .admin-quick { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: .75rem 1rem; }
    .admin-quick h2 { margin-bottom: .2rem; }
    .admin-quick p { margin: .25rem 0 0; }
    .danger-zone { border-color: color-mix(in srgb, var(--danger) 45%, var(--line)); }
  `,
})
export class HistoryPage {
  protected readonly active = inject(ActiveCityStore);
  protected readonly session = inject(SESSION).current;
  protected readonly keycloak = inject(KeycloakService);
  protected readonly authMode = AUTH_MODE;
  private readonly api = inject(HistoryApi);

  protected readonly today = toIsoDate(new Date());
  private readonly initialPeriod = defaultHistoryPeriod();
  private readonly initialComparison = defaultComparison(this.initialPeriod);

  protected readonly sourceLabels = sourceLabels;
  protected readonly statusLabels = statusLabels;
  protected readonly granularityLabels = granularityLabels;
  protected readonly sources = sources;
  protected readonly granularities = granularities;

  protected readonly draftFrom = signal(this.initialPeriod.from);
  protected readonly draftTo = signal(this.initialPeriod.to);
  protected readonly period = signal<HistoryPeriod>(this.initialPeriod);
  protected readonly periodError = signal('');
  protected readonly tab = signal<HistoryTab>('overview');
  protected readonly granularity = signal<Granularite>('MONTH');
  protected readonly page = signal(0);
  protected readonly revision = signal(0);

  protected readonly isAdmin = computed(() => this.session().role === 'admin');
  protected readonly visibleTabs = computed<readonly TabItem[]>(() => this.isAdmin() ? [...userTabs, adminTab] : userTabs);
  protected readonly effectiveTab = computed<HistoryTab>(() =>
    this.tab() === 'admin' && !this.isAdmin() ? 'overview' : this.tab());

  private readonly baseKey = computed(() => {
    const city = this.active.city();
    if (this.session().role === 'visitor' || !city) return null;
    return { cityId: city.id, ...this.period(), revision: this.revision() };
  });
  private readonly overviewKey = computed(() => {
    const base = this.baseKey();
    return base && this.effectiveTab() === 'overview' ? base : null;
  });
  private readonly climateKey = computed(() => {
    const base = this.baseKey();
    return base && this.effectiveTab() === 'climate' ? base : null;
  });
  private readonly compareCurrentKey = computed(() => {
    const base = this.baseKey();
    return base && this.effectiveTab() === 'compare' ? { cityId: base.cityId, revision: base.revision } : null;
  });
  private readonly observationsKey = computed(() => {
    const base = this.baseKey();
    return base && this.effectiveTab() === 'observations'
      ? { cityId: base.cityId, from: base.from, to: base.to, revision: base.revision, page: this.page(), size: 10 }
      : null;
  });
  private readonly importsKey = computed(() => {
    const base = this.baseKey();
    return base && this.effectiveTab() === 'admin' && this.isAdmin()
      ? { cityId: base.cityId, revision: base.revision }
      : null;
  });

  protected readonly stats = remoteContent(this.overviewKey, (key) => key
    ? this.api.getStats(key.cityId, key.from, key.to).pipe(nullOnNotFound())
    : of(null));

  protected readonly evolution = remoteContent(
    computed(() => {
      const key = this.overviewKey();
      return key ? { ...key, granularite: this.granularity() } : null;
    }),
    (key) => key
      ? this.api.getEvolution(key.cityId, key.from, key.to, key.granularite).pipe(nullOnNotFound())
      : of(null),
  );

  protected readonly normals = remoteContent(this.climateKey, (key) => key
    ? this.api.getClimateNormals(key.cityId, key.from, key.to).pipe(nullOnNotFound())
    : of(null));

  protected readonly records = remoteContent(this.climateKey, (key) => key
    ? this.api.getRecords(key.cityId).pipe(nullOnNotFound())
    : of(null));

  protected readonly indicators = remoteContent(this.climateKey, (key) => key
    ? this.api.getIndicators(key.cityId, key.from, key.to).pipe(nullOnNotFound())
    : of(null));

  protected readonly vsCurrent = remoteContent(this.compareCurrentKey, (key) => key
    ? this.api.getVsCurrent(key.cityId).pipe(nullOnMissingHistory())
    : of(null));

  protected readonly observations = remoteContent(
    this.observationsKey,
    (key) => key
      ? this.api.getObservations(key.cityId, key.from, key.to, key.page, key.size).pipe(
        map((page) => page.totalElements === 0 ? null : page),
      )
      : of(null),
  );

  protected readonly imports = remoteContent(
    this.importsKey,
    (key) => key
      ? this.api.getImports(key.cityId, undefined, 0, 10).pipe(
        map((page) => page.totalElements === 0 ? null : page),
      )
      : of(null),
  );

  protected readonly evolutionTemperature = computed(() => {
    const value = this.evolution.state().value;
    if (!value) return [];
    return value.serie.map((point) => ({
      label: evolutionLabel(point, value.granularite),
      value: point.tempMoyenne,
    }));
  });
  protected readonly evolutionRain = computed(() => {
    const value = this.evolution.state().value;
    if (!value) return [];
    return value.serie.map((point) => ({
      label: evolutionLabel(point, value.granularite),
      value: point.precipitationTotale,
    }));
  });
  protected readonly evolutionWind = computed(() => {
    const value = this.evolution.state().value;
    if (!value) return [];
    return value.serie.map((point) => ({
      label: evolutionLabel(point, value.granularite),
      value: point.ventMaxMoyen,
    }));
  });
  protected readonly normalsTemperature = computed(() => {
    const value = this.normals.state().value;
    if (!value) return [];
    return value.mois.map((month) => ({ label: month.libelle, value: month.tempMoyenne }));
  });
  protected readonly normalsRain = computed(() => {
    const value = this.normals.state().value;
    if (!value) return [];
    return value.mois.map((month) => ({ label: month.libelle, value: month.precipitationMoyenneMm }));
  });
  protected readonly recordCards = computed<readonly {
    label: string;
    record: JourRecord | null;
    unit: '°C' | 'mm' | 'km/h' | '%';
  }[]>(() => {
    const value = this.records.state().value;
    if (!value) return [];
    return [
      { label: 'Température maximale', record: value.tempMaxRecord, unit: '°C' },
      { label: 'Température minimale', record: value.tempMinRecord, unit: '°C' },
      { label: 'Pluie maximale', record: value.pluieMaxRecord, unit: 'mm' },
      { label: 'Vent maximal', record: value.ventMaxRecord, unit: 'km/h' },
      { label: 'Humidité maximale', record: value.humiditeMaxRecord, unit: '%' },
    ];
  });
  protected readonly indicatorCards = computed<readonly { label: string; value: string | number; hint: string }[]>(() => {
    const value = this.indicators.state().value;
    if (!value) return [];
    const decimal = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 1 });
    return [
      { label: 'Jours d’été', value: value.joursEte, hint: 'T max ≥ 25 °C' },
      { label: 'Jours chauds', value: value.joursChauds, hint: 'T max ≥ 30 °C' },
      { label: 'Jours très chauds', value: value.joursTresChauds, hint: 'T max ≥ 35 °C' },
      { label: 'Nuits tropicales', value: value.nuitsTropicales, hint: 'T min ≥ 20 °C' },
      { label: 'Jours de gel', value: value.joursGel, hint: 'T min < 0 °C' },
      { label: 'Jours pluvieux', value: value.joursPluvieux, hint: 'Pluie ≥ 1 mm' },
      { label: 'Fortes pluies', value: value.joursFortePluie, hint: 'Pluie ≥ 20 mm' },
      { label: 'Jours secs', value: value.joursSecs, hint: 'Pluie < 1 mm' },
      { label: 'Sécheresse la plus longue', value: value.plusLongueSecheresseJours, hint: 'jours consécutifs secs' },
      { label: 'Période pluvieuse la plus longue', value: value.plusLonguePeriodePluvieuseJours, hint: 'jours consécutifs' },
      { label: 'Vague de chaleur la plus longue', value: value.plusLongueVagueChaleurJours, hint: 'jours ≥ 35 °C' },
      { label: 'Degrés-jours de croissance', value: decimal.format(value.degresJoursCroissanceBase10 ?? 0), hint: 'base 10 °C' },
    ];
  });

  // --- Comparaison ---
  protected readonly compareForm = new FormGroup({
    periodAFrom: new FormControl(this.initialComparison.periodAFrom, { nonNullable: true }),
    periodATo: new FormControl(this.initialComparison.periodATo, { nonNullable: true }),
    periodBFrom: new FormControl(this.initialComparison.periodBFrom, { nonNullable: true }),
    periodBTo: new FormControl(this.initialComparison.periodBTo, { nonNullable: true }),
  });
  protected readonly appliedComparison = signal<ComparisonPeriods | null>(null);
  protected readonly compareError = signal('');

  protected readonly comparison = remoteContent(
    computed(() => {
      const base = this.baseKey();
      const periods = this.appliedComparison();
      return base && periods && this.effectiveTab() === 'compare'
        ? { cityId: base.cityId, revision: base.revision, ...periods }
        : null;
    }),
    (key) => key
      ? this.api.comparePeriods(key.cityId, key.periodAFrom, key.periodATo, key.periodBFrom, key.periodBTo)
        .pipe(nullOnMissingHistory())
      : of(null),
  );

  // --- Actions ---
  protected readonly exportAction = new FormAction();
  protected readonly exportNotice = signal('');
  protected readonly syncWrite = new FormAction();
  protected readonly syncResult = signal<ObservationDto | null>(null);
  protected readonly importWrite = new FormAction();
  protected readonly importResult = signal<ImportResponse | null>(null);
  protected readonly deleteAllWrite = new FormAction();
  protected readonly pendingDeleteAll = signal(false);
  protected readonly adminNotice = signal('');

  // --- Observations admin ---
  protected readonly observationForm = new FormGroup({
    dateObservation: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    tempMin: new FormControl('', { nonNullable: true }),
    tempMax: new FormControl('', { nonNullable: true }),
    tempMoy: new FormControl('', { nonNullable: true }),
    precipitationMm: new FormControl('', { nonNullable: true }),
    ventMaxKmh: new FormControl('', { nonNullable: true }),
    humiditePct: new FormControl('', { nonNullable: true }),
    source: new FormControl<SourceDonnees>('MANUEL', { nonNullable: true, validators: [Validators.required] }),
  });
  protected readonly observationEditingId = signal<number | null>(null);
  protected readonly observationWrite = new FormAction();
  protected readonly observationDelete = new FormAction();
  protected readonly pendingObservationDelete = signal<ObservationDto | null>(null);
  protected readonly observationsNotice = signal('');

  protected readonly importForm = new FormGroup({
    dateDebut: new FormControl(this.importDefaultDate(30), { nonNullable: true, validators: [Validators.required] }),
    dateFin: new FormControl(this.importDefaultDate(1), { nonNullable: true, validators: [Validators.required] }),
  });

  constructor() {
    effect(() => {
      this.active.city()?.id;
      this.period();
      untracked(() => {
        this.page.set(0);
        this.syncResult.set(null);
        this.importResult.set(null);
        this.adminNotice.set('');
        this.observationsNotice.set('');
      });
    });
  }

  // --- Période ---
  protected setDraftFrom(event: Event): void {
    this.draftFrom.set((event.target as HTMLInputElement).value);
  }

  protected setDraftTo(event: Event): void {
    this.draftTo.set((event.target as HTMLInputElement).value);
  }

  protected applyPeriod(): void {
    const from = this.draftFrom();
    const to = this.draftTo();
    if (!from || !to) {
      this.periodError.set('Choisissez une date de début et une date de fin.');
      return;
    }
    if (from > to) {
      this.periodError.set('La date de début doit être antérieure ou égale à la date de fin.');
      return;
    }
    if (to > this.today) {
      this.periodError.set('La date de fin ne peut pas être dans le futur.');
      return;
    }
    this.periodError.set('');
    this.period.set({ from, to });
    const defaults = defaultComparison({ from, to });
    this.compareForm.reset(defaults);
    this.appliedComparison.set(null);
    this.compareError.set('');
  }

  protected usePreset(preset: PeriodPreset): void {
    const period = periodForPreset(preset);
    this.draftFrom.set(period.from);
    this.draftTo.set(period.to);
    this.applyPeriod();
  }

  // --- Affichage ---
  protected displayDate(value: string): string {
    return formatShortDate(value);
  }

  protected evolutionLabel = evolutionLabel;

  // --- Observations ---
  protected previousPage(): void {
    this.page.update((page) => Math.max(0, page - 1));
  }

  protected nextPage(): void {
    this.page.update((page) => page + 1);
  }

  protected openObservation(modal: Modal, trigger: HTMLElement, observation?: ObservationDto): void {
    const city = this.active.city();
    if (!city) return;
    this.observationEditingId.set(observation?.id ?? null);
    this.observationWrite.error.set('');
    const fallbackDate = this.period().to <= this.today ? this.period().to : this.today;
    this.observationForm.reset({
      dateObservation: observation?.dateObservation ?? fallbackDate,
      tempMin: formatNumberInput(observation?.tempMin),
      tempMax: formatNumberInput(observation?.tempMax),
      tempMoy: formatNumberInput(observation?.tempMoy),
      precipitationMm: formatNumberInput(observation?.precipitationMm),
      ventMaxKmh: formatNumberInput(observation?.ventMaxKmh),
      humiditePct: formatNumberInput(observation?.humiditePct),
      source: observation?.source ?? 'MANUEL',
    });
    modal.show(trigger);
  }

  protected saveObservation(modal: Modal): void {
    const city = this.active.city();
    if (!city || this.observationWrite.busy()) return;
    const raw = this.observationForm.getRawValue();
    const numeric = {
      tempMin: parseOptionalNumber(raw.tempMin),
      tempMax: parseOptionalNumber(raw.tempMax),
      tempMoy: parseOptionalNumber(raw.tempMoy),
      precipitationMm: parseOptionalNumber(raw.precipitationMm),
      ventMaxKmh: parseOptionalNumber(raw.ventMaxKmh),
      humiditePct: parseOptionalNumber(raw.humiditePct),
    };
    if (Object.values(numeric).some((value) => value !== null && Number.isNaN(value))) {
      this.observationWrite.error.set('Saisissez des nombres valides.');
      return;
    }
    if (numeric.tempMin !== null && numeric.tempMax !== null && numeric.tempMin > numeric.tempMax) {
      this.observationWrite.error.set('La température minimale doit être inférieure ou égale à la température maximale.');
      return;
    }
    if (!raw.dateObservation) {
      this.observationWrite.error.set('La date d’observation est obligatoire.');
      return;
    }
    const request: ObservationRequest = {
      villeId: city.id,
      villeNom: city.name,
      dateObservation: raw.dateObservation,
      ...numeric,
      source: raw.source,
    };
    const editingId = this.observationEditingId();
    const action = editingId === null
      ? this.api.createObservation(request)
      : this.api.updateObservation(editingId, request);
    this.observationWrite.run(action, () => {
      modal.close();
      this.observationEditingId.set(null);
      this.observationsNotice.set(editingId === null ? 'Observation créée.' : 'Observation modifiée.');
      this.revision.update((value) => value + 1);
    });
  }

  protected openDeleteObservation(modal: Modal, trigger: HTMLElement, observation: ObservationDto): void {
    this.pendingObservationDelete.set(observation);
    this.observationDelete.error.set('');
    modal.show(trigger);
  }

  protected confirmDeleteObservation(modal: Modal): void {
    const observation = this.pendingObservationDelete();
    if (!observation || this.observationDelete.busy()) return;
    this.observationDelete.run(this.api.deleteObservation(observation.id), () => {
      modal.close();
      this.pendingObservationDelete.set(null);
      this.observationsNotice.set('Observation supprimée.');
      this.revision.update((value) => value + 1);
    });
  }

  // --- Export ---
  protected exportCsv(): void {
    const city = this.active.city();
    if (!city || this.exportAction.busy()) return;
    this.exportNotice.set('');
    this.exportAction.run(this.api.exportCsv(city.id, this.period().from, this.period().to), (blob) => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `historique-${city.id}.csv`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      this.exportNotice.set('Export CSV téléchargé.');
    });
  }

  // --- Comparaison ---
  protected compare(): void {
    const raw = this.compareForm.getRawValue();
    if (!raw.periodAFrom || !raw.periodATo || !raw.periodBFrom || !raw.periodBTo) {
      this.compareError.set('Complétez les dates des deux périodes.');
      return;
    }
    if (raw.periodAFrom > raw.periodATo || raw.periodBFrom > raw.periodBTo) {
      this.compareError.set('Chaque date de début doit être antérieure ou égale à sa date de fin.');
      return;
    }
    this.compareError.set('');
    this.appliedComparison.set({ ...raw });
  }

  // --- Administration ---
  protected syncCurrent(): void {
    const city = this.active.city();
    if (!city || this.syncWrite.busy()) return;
    this.syncResult.set(null);
    this.syncWrite.run(this.api.syncCurrent(city.id), (observation) => {
      this.syncResult.set(observation);
      this.revision.update((value) => value + 1);
    });
  }

  protected runImport(): void {
    const city = this.active.city();
    if (!city || this.importWrite.busy()) return;
    const raw = this.importForm.getRawValue();
    if (!raw.dateDebut || !raw.dateFin) {
      this.importWrite.error.set('Choisissez une date de début et une date de fin.');
      return;
    }
    if (raw.dateDebut > raw.dateFin) {
      this.importWrite.error.set('La date de début doit être antérieure ou égale à la date de fin.');
      return;
    }
    if (raw.dateFin > this.today) {
      this.importWrite.error.set('La date de fin ne peut pas être dans le futur.');
      return;
    }
    this.importResult.set(null);
    this.importWrite.run(
      this.api.importHistorical({ villeId: city.id, dateDebut: raw.dateDebut, dateFin: raw.dateFin }),
      (result) => {
        this.importResult.set(result);
        this.revision.update((value) => value + 1);
      },
    );
  }

  protected openDeleteAll(modal: Modal, trigger: HTMLElement): void {
    this.pendingDeleteAll.set(true);
    this.deleteAllWrite.error.set('');
    this.adminNotice.set('');
    modal.show(trigger);
  }

  protected confirmDeleteAll(modal: Modal): void {
    const city = this.active.city();
    if (!city || this.deleteAllWrite.busy()) return;
    this.deleteAllWrite.run(this.api.deleteCityObservations(city.id), (result) => {
      modal.close();
      this.pendingDeleteAll.set(false);
      this.adminNotice.set(`${result.nbSupprimees} observation(s) supprimée(s) pour ${city.name}.`);
      this.revision.update((value) => value + 1);
    });
  }

  private importDefaultDate(daysAgo: number): string {
    const date = new Date();
    date.setDate(date.getDate() - daysAgo);
    return toIsoDate(date);
  }
}
