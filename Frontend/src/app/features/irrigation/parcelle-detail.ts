import { Component, computed, inject, input, output, signal, OnInit } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { IrrigationApi } from './data/irrigation-api';
import { 
  Parcelle, 
  Bilan, 
  DecisionIrrigation, 
  Irrigation, 
  IrrigationRequest, 
  RapportCampagne,
  Restriction 
} from './data/irrigation-models';
import { FormAction } from '../../shared/ui/form-action';
import { remoteContent } from '../../shared/data/remote-content';
import { ContentState } from '../../shared/ui/content-state';
import { Modal } from '../../shared/ui/modal';

@Component({
  selector: 'app-parcelle-detail',
  imports: [ContentState, ReactiveFormsModule, Modal],
  template: `
    <div class="section-stack">
      <!-- En-tête -->
      <div class="card">
        <div class="heading-row">
          <h2>{{ parcelle().nom }}</h2>
          <button type="button" class="button button-secondary" (click)="close.emit()">Fermer</button>
        </div>
        <p class="muted">
          {{ parcelle().cultureNom }} · {{ parcelle().surfaceHa }} ha · 
          Statut : <strong>{{ parcelle().statut }}</strong> · 
          Jour {{ parcelle().jourCycle }}/{{ parcelle().dureeCycle }}
        </p>
      </div>

      <!-- Bandeau parcelle terminée -->
      @if (parcelle().statut === 'TERMINEE') {
        <div class="card" style="border-left: 4px solid var(--warning); background-color: var(--warning-bg, #fff3cd);">
          <p><strong>⚠️ Parcelle terminée (cycle clos ou ville supprimée)</strong></p>
          <p class="muted">Les actions de calcul et d'irrigation sont désactivées. La consultation des données reste disponible.</p>
        </div>
      }

      <!-- Restrictions actives -->
      @if (restrictions().length > 0) {
        <div class="card" style="border-left: 4px solid var(--danger);">
          <h3>⚠️ Restrictions en vigueur</h3>
          @for (restriction of restrictions(); track restriction.id) {
            <p><strong>{{ restriction.motif }}</strong></p>
            <p class="muted">Du {{ restriction.dateDebut }} au {{ restriction.dateFin }}</p>
          }
        </div>
      }

      <!-- Bilan -->
      <div class="card">
        <div class="heading-row">
          <h3>Bilan hydrique</h3>
          <div style="display: flex; gap: 0.5rem;">
            <button type="button" class="button" 
              [disabled]="bilanAction.busy() || recalculAction.busy() || parcelle().statut === 'TERMINEE'" 
              [title]="parcelle().statut === 'TERMINEE' ? 'Parcelle terminée : calcul désactivé' : ''"
              (click)="calculerBilan()">
              {{ bilanAction.busy() ? 'Calcul…' : 'Calculer / Mettre à jour' }}
            </button>
            <button type="button" class="button button-secondary" #recalcBtn
              [disabled]="bilanAction.busy() || recalculAction.busy() || parcelle().statut === 'TERMINEE'"
              [title]="parcelle().statut === 'TERMINEE' ? 'Parcelle terminée : recalcul désactivé' : ''"
              (click)="confirmRecalcul(confirmRecalculModal, recalcBtn)">
              {{ recalculAction.busy() ? 'Recalcul…' : 'Recalculer tout' }}
            </button>
          </div>
        </div>
        
        @if (bilanAction.error()) {
          <p role="alert" class="error-text">{{ bilanAction.error() }}</p>
        }

        @if (recalculAction.error()) {
          <p role="alert" class="error-text">{{ recalculAction.error() }}</p>
        }

        @if (bilanMessage()) {
          <p role="status" class="info-text">{{ bilanMessage() }}</p>
        }

        @if (recalculMessage()) {
          <p role="status" class="info-text">{{ recalculMessage() }}</p>
        }

        @if (dernierBilan()) {
          <div class="chart-grid">
            <div>
              <p class="muted">Stade</p>
              <p><strong>{{ dernierBilan()!.stade }}</strong></p>
            </div>
            <div>
              <p class="muted">Coefficient Kc</p>
              <p><strong>{{ formatValue(dernierBilan()!.kc) }}</strong></p>
            </div>
            <div>
              <p class="muted">ETc (mm)</p>
              <p><strong>{{ formatValue(dernierBilan()!.etcMm) }}</strong></p>
            </div>
            <div>
              <p class="muted">Pluie (mm)</p>
              <p><strong>{{ formatValue(dernierBilan()!.pluieMm) }}</strong></p>
            </div>
            <div>
              <p class="muted">Irrigation (mm)</p>
              <p><strong>{{ formatValue(dernierBilan()!.irrigationMm) }}</strong></p>
            </div>
            <div>
              <p class="muted">Drainage (mm)</p>
              <p><strong>{{ formatValue(dernierBilan()!.drainageMm) }}</strong></p>
            </div>
            <div>
              <p class="muted">Réserve (mm)</p>
              <p><strong>{{ formatValue(dernierBilan()!.reserveMm) }}</strong></p>
            </div>
            <div>
              <p class="muted">Taux</p>
              <p><strong>{{ formatValue(dernierBilan()!.tauxRemplissage, ' %') }}</strong></p>
            </div>
            <div>
              <p class="muted">Autonomie</p>
              <p><strong>{{ formatValue(dernierBilan()!.autonomieJours, ' jours') }}</strong></p>
            </div>
          </div>
        } @else {
          <p class="muted">Aucun bilan calculé. Cliquez sur « Calculer » pour créer le premier bilan (nécessite des données météo et au moins un jour complet depuis le semis).</p>
        }
      </div>

      <!-- Décision d'irrigation -->
      <div class="card">
        <div class="heading-row">
          <h3>Décision d'irrigation</h3>
          <button type="button" class="button" 
            [disabled]="decisionAction.busy() || parcelle().statut === 'TERMINEE'" 
            [title]="parcelle().statut === 'TERMINEE' ? 'Parcelle terminée : décision désactivée' : ''"
            (click)="obtenirDecision()">
            {{ decisionAction.busy() ? 'Chargement…' : 'Que dois-je faire ?' }}
          </button>
        </div>

        @if (decisionAction.error()) {
          <p role="alert" class="error-text">{{ decisionAction.error() }}</p>
        }

        @if (decision()) {
          <div class="badge" 
            [class.badge-success]="decision()!.decision === 'PAS_BESOIN'"
            [class.badge-error]="decision()!.decision === 'IRRIGUER' || decision()!.decision === 'RESTREINT'">
            {{ decisionLabel(decision()!.decision) }}
          </div>
          <p style="margin-top: 0.5rem;"><strong>{{ decision()!.message }}</strong></p>
          
          @if (decision()!.prevision === 'INDISPONIBLE' && (decision()!.decision === 'IRRIGUER' || decision()!.decision === 'ATTENDRE_PLUIE')) {
            <p class="error-text">⚠️ Prévisions de pluie indisponibles : la décision est prise sans elles.</p>
          }

          @if (decision()!.besoinMm !== null) {
            <p class="muted">Besoin : {{ decision()!.besoinMm }} mm · Durée : {{ decision()!.dureeH }} h</p>
            @if (decision()!.fenetre) {
              <p class="muted">Fenêtre horaire recommandée : {{ decision()!.fenetre }}</p>
            }
            @if (decision()!.repartirSur2Jours) {
              <p class="muted">Répartir sur 2 jours</p>
            }
          }

          @if (decision()!.probabilitePluie !== null) {
            <p class="muted">Probabilité de pluie : {{ decision()!.probabilitePluie }}%</p>
          }

          @if (decision()!.restriction) {
            <p class="error-text">Restriction : {{ decision()!.restriction!.motif }}</p>
          }
        }
      </div>

      <!-- Irrigations -->
      <div class="card">
        <div class="heading-row">
          <h3>Irrigations déclarées</h3>
          <button type="button" class="button" #addIrrigation 
            [disabled]="parcelle().statut === 'TERMINEE'"
            [title]="parcelle().statut === 'TERMINEE' ? 'Parcelle terminée : déclaration désactivée' : ''"
            (click)="showIrrigationForm(irrigationModal, addIrrigation)">
            Déclarer une irrigation
          </button>
        </div>

        <app-content-state 
          [status]="irrigationsState().status" 
          emptyMessage="Aucune irrigation déclarée pour cette parcelle."
          (retry)="irrigationsContent.retry()">
          @if (irrigationsState().value) {
            <table>
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Durée (h)</th>
                  <th>Volume (m³)</th>
                  <th>Quantité efficace (mm)</th>
                  <th>Statut</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (irrigation of irrigationsState().value; track irrigation.id) {
                  <tr>
                    <td>{{ irrigation.dateIrrigation }}</td>
                    <td>{{ irrigation.dureeH }}</td>
                    <td>{{ irrigation.volumeM3 }}</td>
                    <td>{{ irrigation.quantiteMm.toFixed(1) }}</td>
                    <td>
                      @if (irrigation.priseEnCompte) {
                        <span class="badge badge-success">Comptée dans le bilan</span>
                      } @else if (irrigation.priseEnCompteLe) {
                        <span class="muted">Sera comptée le {{ formatDate(irrigation.priseEnCompteLe) }}</span>
                      } @else {
                        <span class="muted">En attente</span>
                      }
                    </td>
                    <td>
                      <div class="form-buttons">
                        <button type="button" class="button button-secondary" #editBtn
                          [disabled]="irrigationAction.busy()"
                          (click)="editIrrigation(irrigation, irrigationModal, editBtn)">Modifier</button>
                        <button type="button" class="button button-secondary destructive" #deleteBtn
                          [disabled]="irrigationAction.busy()"
                          (click)="confirmDeleteIrrigation(irrigation, confirmModal, deleteBtn)">Supprimer</button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          }
        </app-content-state>
      </div>

      <!-- Rapport de campagne -->
      <div class="card">
        <div class="heading-row">
          <h3>Rapport de campagne</h3>
          <button type="button" class="button" [disabled]="rapportAction.busy()" (click)="chargerRapport()">
            {{ rapportAction.busy() ? 'Chargement…' : 'Afficher le rapport' }}
          </button>
        </div>

        @if (rapportAction.error()) {
          <p role="alert" class="error-text">{{ rapportAction.error() }}</p>
        }

        @if (rapport()) {
          <div class="chart-grid">
            <div>
              <p class="muted">Total ETc</p>
              <p><strong>{{ formatDecimal(rapport()!.totalEtcMm, 2, 'mm') }}</strong></p>
            </div>
            <div>
              <p class="muted">Total Pluie</p>
              <p><strong>{{ formatDecimal(rapport()!.totalPluieMm, 2, 'mm') }}</strong></p>
            </div>
            <div>
              <p class="muted">Irrigation comptée</p>
              <p><strong>{{ formatDecimal(rapport()!.totalIrrigationMm, 2, 'mm') }}</strong></p>
            </div>
            @if (rapport()!.irrigationEnAttenteMm && rapport()!.irrigationEnAttenteMm! > 0) {
              <div>
                <p class="muted">Irrigation en attente</p>
                <p><strong>{{ formatDecimal(rapport()!.irrigationEnAttenteMm!, 2, 'mm') }}</strong></p>
                <p class="muted" style="font-size: 0.8rem;">Prise en compte dans le bilan de demain</p>
              </div>
            }
            <div>
              <p class="muted">Total Volume irrigué</p>
              <p><strong>{{ formatDecimal(rapport()!.totalVolumeM3Irrigue, 2, 'm³') }}</strong></p>
            </div>
            <div>
              <p class="muted">Drainage</p>
              <p><strong>{{ formatDecimal(rapport()!.totalDrainageMm, 2, 'mm') }}</strong></p>
            </div>
            <div>
              <p class="muted">Jours sous seuil</p>
              <p><strong>{{ formatValue(rapport()!.joursSousSeuil) }}</strong></p>
            </div>
            <div>
              <p class="muted">Taux moyen</p>
              <p><strong>{{ formatDecimal(rapport()!.tauxMoyen, 2, '%') }}</strong></p>
            </div>
            <div>
              <p class="muted">Nombre de bilans</p>
              <p><strong>{{ rapport()!.nbJoursBilan }}</strong></p>
            </div>
          </div>
        }
      </div>
    </div>

    <!-- Modal irrigation -->
    <app-modal #irrigationModal [label]="irrigationLabel()" 
      closeLabel="" (closed)="cancelIrrigation()">
      <form [formGroup]="irrigationForm" (ngSubmit)="saveIrrigation(irrigationModal)">
        <label>
          Date d'irrigation
          <input class="field" formControlName="dateIrrigation" type="date" 
            [min]="parcelle().dateSemis" [max]="today" required />
          @if (irrigationForm.controls.dateIrrigation.invalid && irrigationForm.controls.dateIrrigation.touched) {
            <span class="error-text">La date doit être entre la date de semis et aujourd'hui</span>
          }
        </label>

        <label>
          Durée (heures)
          <input class="field" formControlName="dureeH" type="number" step="0.1" min="0.1" required />
          <p class="muted" style="margin-top: 0.25rem; font-size: 0.85rem;">
            Le volume et la quantité efficace en mm sont calculés automatiquement 
            (durée × débit de la pompe, avec le rendement du mode d'irrigation).
          </p>
          @if (estimationVolume()) {
            <p class="muted" style="margin-top: 0.25rem; font-size: 0.85rem;">
              <strong>Estimation :</strong> ≈ {{ estimationVolume()!.volumeM3.toFixed(1) }} m³ / 
              {{ estimationVolume()!.quantiteMm.toFixed(1) }} mm
            </p>
          }
        </label>

        @if (irrigationAction.error()) {
          <p role="alert" class="error-text">{{ irrigationAction.error() }}</p>
        }

        <div class="form-buttons">
          <button type="submit" class="button" [disabled]="irrigationForm.invalid || irrigationAction.busy()">
            Enregistrer
          </button>
          <button type="button" class="button button-secondary" (click)="irrigationModal.close()" 
            [disabled]="irrigationAction.busy()">
            Annuler
          </button>
        </div>
      </form>
    </app-modal>

    <!-- Modal confirmation suppression -->
    <app-modal #confirmModal label="Confirmer la suppression" closeLabel="Annuler" (closed)="cancelDelete()">
      @if (irrigationToDelete()) {
        <p>Supprimer l'irrigation du {{ irrigationToDelete()!.dateIrrigation }} ({{ irrigationToDelete()!.dureeH }}h) ?</p>
        @if (irrigationAction.error()) {
          <p role="alert" class="error-text">{{ irrigationAction.error() }}</p>
        }
        <button type="button" class="button destructive" [disabled]="irrigationAction.busy()"
          (click)="deleteIrrigation(confirmModal)">
          Confirmer la suppression
        </button>
      }
    </app-modal>

    <!-- Modal confirmation recalcul -->
    <app-modal #confirmRecalculModal label="Confirmer le recalcul" closeLabel="Annuler">
      <p><strong>Recalculer tous les bilans de cette parcelle ?</strong></p>
      <p class="muted" style="margin-top: 0.5rem;">
        Cette opération va recalculer l'ensemble des bilans hydriques depuis le semis. 
        Les irrigations déclarées seront réintégrées dans les bilans correspondants.
      </p>
      @if (recalculAction.error()) {
        <p role="alert" class="error-text">{{ recalculAction.error() }}</p>
      }
      <div class="form-buttons" style="margin-top: 1rem;">
        <button type="button" class="button" [disabled]="recalculAction.busy()"
          (click)="recalculerBilans(confirmRecalculModal)">
          {{ recalculAction.busy() ? 'Recalcul en cours…' : 'Confirmer le recalcul' }}
        </button>
        <button type="button" class="button button-secondary" (click)="confirmRecalculModal.close()"
          [disabled]="recalculAction.busy()">
          Annuler
        </button>
      </div>
    </app-modal>
  `,
  styles: `
    table {
      width: 100%;
      border-collapse: collapse;
      margin-top: 1rem;
    }
    th, td {
      padding: 0.5rem;
      text-align: left;
      border-bottom: 1px solid var(--line);
    }
    .form-buttons {
      display: flex;
      gap: 0.5rem;
      margin-top: 1rem;
    }
    .destructive:not(:disabled) {
      color: var(--danger);
    }
    .badge {
      display: inline-block;
      padding: 0.25rem 0.75rem;
      border-radius: 1rem;
      font-weight: bold;
      font-size: 0.9rem;
    }
    .badge-success {
      background: color-mix(in srgb, #4faa7b 24%, var(--surface));
      color: var(--text);
    }
    .badge-error {
      background: color-mix(in srgb, var(--danger) 24%, var(--surface));
      color: var(--danger);
    }
  `,
})
export class ParcelleDetail implements OnInit {
  readonly parcelle = input.required<Parcelle>();
  readonly close = output<void>();
  readonly changed = output<void>();

  private readonly api = inject(IrrigationApi);
  
  protected readonly bilanAction = new FormAction();
  protected readonly decisionAction = new FormAction();
  protected readonly rapportAction = new FormAction();
  protected readonly irrigationAction = new FormAction();
  protected readonly recalculAction = new FormAction();
  
  protected readonly today = new Date().toISOString().split('T')[0];
  protected readonly dernierBilan = signal<Bilan | null>(null);
  protected readonly decision = signal<DecisionIrrigation | null>(null);
  protected readonly rapport = signal<RapportCampagne | null>(null);
  protected readonly restrictions = signal<Restriction[]>([]);
  protected readonly bilanMessage = signal<string>('');
  protected readonly recalculMessage = signal<string>('');
  
  protected readonly irrigationToEdit = signal<Irrigation | null>(null);
  protected readonly irrigationToDelete = signal<Irrigation | null>(null);

  // Chargement des irrigations
  private readonly refreshTrigger = signal(0);
  protected readonly irrigationsContent = remoteContent(
    computed(() => [this.parcelle().id, this.refreshTrigger()] as const),
    ([parcelleId]) => this.api.getIrrigations(parcelleId)
  );
  protected readonly irrigationsState = this.irrigationsContent.state;

  protected readonly irrigationForm = new FormGroup({
    dateIrrigation: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    dureeH: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0.1)] }),
  });

  // Estimation du volume et de la quantité (optionnel)
  protected readonly estimationVolume = computed(() => {
    const dureeH = this.irrigationForm.controls.dureeH.value;
    if (!dureeH || dureeH <= 0) return null;
    
    const parcelle = this.parcelle();
    const volumeM3 = dureeH * parcelle.debitPompeM3h;
    
    // Rendements par mode d'irrigation
    const rendements: Record<string, number> = {
      'GOUTTE': 0.9,
      'ASPERSION': 0.75,
      'GRAVITAIRE': 0.6,
    };
    const rendement = rendements[parcelle.modeIrrigation] ?? 1;
    
    // Quantité efficace en mm = (volume × rendement) / (surface en m²) × 1000
    const quantiteMm = (volumeM3 * rendement) / (parcelle.surfaceHa * 10000) * 1000;
    
    return { volumeM3, quantiteMm };
  });

  constructor() {
    // Validation personnalisée pour la date d'irrigation
    this.irrigationForm.controls.dateIrrigation.addValidators((control) => {
      const value = control.value;
      const parcelle = this.parcelle();
      if (!parcelle) return null;
      const dateSemis = parcelle.dateSemis;
      if (value && (value < dateSemis || value > this.today)) {
        return { invalidDate: true };
      }
      return null;
    });
  }

  ngOnInit(): void {
    // Charger les restrictions actives
    this.api.getRestrictionsActives(this.parcelle().villeId).subscribe({
      next: (restrictions) => this.restrictions.set(restrictions),
      error: () => this.restrictions.set([]),
    });

    // Charger le dernier bilan s'il existe
    if (this.parcelle().dernierBilan) {
      this.dernierBilan.set(this.parcelle().dernierBilan);
    }
  }

  protected calculerBilan(): void {
    const parcelle = this.parcelle();
    if (parcelle.statut === 'TERMINEE') {
      this.bilanMessage.set('Parcelle terminée : aucun nouveau calcul.');
      return;
    }

    this.bilanAction.run(
      this.api.calculerBilan(parcelle.id),
      (bilans) => {
        // Recharger le dernier bilan d'abord
        this.api.getDernierBilan(parcelle.id).subscribe({
          next: (bilan) => {
            this.dernierBilan.set(bilan);
            // Message selon le nombre de bilans créés
            if (bilans.length === 0) {
              this.bilanMessage.set('Bilan déjà à jour.');
            } else {
              this.bilanMessage.set(`${bilans.length} nouveau(x) bilan(s) calculé(s).`);
            }
          },
          error: () => {
            // 404 = aucun bilan n'existe encore
            this.dernierBilan.set(null);
            if (bilans.length === 0) {
              this.bilanMessage.set('Aucun bilan disponible. Le calcul nécessite des données météo et au moins un jour complet depuis le semis.');
            } else {
              this.bilanMessage.set(`${bilans.length} nouveau(x) bilan(s) calculé(s).`);
            }
          },
        });

        // Recharger le rapport si déjà chargé
        if (this.rapport()) {
          this.chargerRapport();
        }

        // Signaler le changement pour rafraîchir la liste des parcelles
        this.changed.emit();
      }
    );
  }

  protected obtenirDecision(): void {
    this.decisionAction.run(
      this.api.getDecision(this.parcelle().id),
      (decision) => this.decision.set(decision)
    );
  }

  protected chargerRapport(): void {
    this.rapportAction.run(
      this.api.getRapport(this.parcelle().id),
      (rapport) => this.rapport.set(rapport)
    );
  }

  protected showIrrigationForm(modal: Modal, trigger: HTMLElement): void {
    this.irrigationToEdit.set(null);
    this.irrigationForm.reset({ dateIrrigation: this.today, dureeH: 1 });
    this.irrigationAction.error.set('');
    modal.show(trigger);
  }

  protected editIrrigation(irrigation: Irrigation, modal: Modal, trigger: HTMLElement): void {
    this.irrigationToEdit.set(irrigation);
    this.irrigationForm.patchValue({
      dateIrrigation: irrigation.dateIrrigation,
      dureeH: irrigation.dureeH,
    });
    this.irrigationAction.error.set('');
    modal.show(trigger);
  }

  protected saveIrrigation(modal: Modal): void {
    if (this.irrigationForm.invalid) return;

    const values = this.irrigationForm.getRawValue();
    const request: IrrigationRequest = {
      dateIrrigation: values.dateIrrigation,
      dureeH: values.dureeH,
    };

    const existing = this.irrigationToEdit();
    const observable = existing
      ? this.api.updateIrrigation(this.parcelle().id, existing.id, request)
      : this.api.declareIrrigation(this.parcelle().id, request);

    this.irrigationAction.run(observable, () => {
      modal.close();
      this.refreshTrigger.update(v => v + 1);
      this.changed.emit();
      
      // Recharger le dernier bilan
      this.api.getDernierBilan(this.parcelle().id).subscribe({
        next: (bilan) => this.dernierBilan.set(bilan),
        error: () => this.dernierBilan.set(null),
      });

      // Recharger le rapport si déjà chargé
      if (this.rapport()) {
        this.chargerRapport();
      }
    });
  }

  protected cancelIrrigation(): void {
    this.irrigationToEdit.set(null);
    this.irrigationForm.reset();
  }

  protected confirmDeleteIrrigation(irrigation: Irrigation, modal: Modal, trigger: HTMLElement): void {
    this.irrigationToDelete.set(irrigation);
    this.irrigationAction.error.set('');
    modal.show(trigger);
  }

  protected deleteIrrigation(modal: Modal): void {
    const irrigation = this.irrigationToDelete();
    if (!irrigation) return;

    this.irrigationAction.run(
      this.api.deleteIrrigation(this.parcelle().id, irrigation.id),
      () => {
        modal.close();
        this.refreshTrigger.update(v => v + 1);
        this.changed.emit();
        
        // Recharger le dernier bilan
        this.api.getDernierBilan(this.parcelle().id).subscribe({
          next: (bilan) => this.dernierBilan.set(bilan),
          error: () => this.dernierBilan.set(null),
        });

        // Recharger le rapport si déjà chargé
        if (this.rapport()) {
          this.chargerRapport();
        }
      }
    );
  }

  protected cancelDelete(): void {
    this.irrigationToDelete.set(null);
  }

  protected decisionLabel(decision: string): string {
    const labels: Record<string, string> = {
      'PAS_BESOIN': 'Pas besoin d\'irriguer',
      'IRRIGUER': 'Irriguer maintenant',
      'ATTENDRE_PLUIE': 'Attendre la pluie',
      'RESTREINT': 'Irrigation restreinte',
    };
    return labels[decision] ?? decision;
  }

  protected irrigationLabel(): string {
    return this.irrigationToEdit() ? 'Modifier une irrigation' : 'Déclarer une irrigation';
  }

  protected formatValue(value: number | null | undefined, unit: string = ''): string {
    if (value === null || value === undefined) return '—';
    return unit ? `${value}${unit}` : String(value);
  }

  protected formatDecimal(value: number | null | undefined, decimals: number = 2, unit: string = ''): string {
    if (value === null || value === undefined) return '—';
    const formatted = value.toLocaleString('fr-FR', {
      minimumFractionDigits: decimals,
      maximumFractionDigits: decimals,
    });
    return unit ? `${formatted} ${unit}` : formatted;
  }

  // Public pour les tests
  public formatDate(dateStr: string): string {
    // Format date YYYY-MM-DD en format français JJ/MM/YYYY
    const date = new Date(dateStr);
    return date.toLocaleDateString('fr-FR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric'
    });
  }

  protected confirmRecalcul(modal: Modal, trigger: HTMLElement): void {
    this.recalculAction.error.set('');
    this.recalculMessage.set('');
    modal.show(trigger);
  }

  protected recalculerBilans(modal: Modal): void {
    this.recalculAction.run(
      this.api.recalculerBilans(this.parcelle().id),
      (result) => {
        modal.close();
        this.recalculMessage.set(`${result.nbBilansRecalcules} bilan(s) recalculé(s).`);
        
        // Recharger le dernier bilan
        this.api.getDernierBilan(this.parcelle().id).subscribe({
          next: (bilan) => this.dernierBilan.set(bilan),
          error: () => this.dernierBilan.set(null),
        });

        // Recharger le rapport si déjà chargé
        if (this.rapport()) {
          this.chargerRapport();
        }

        // Recharger la liste des irrigations pour mettre à jour le statut
        this.refreshTrigger.update(v => v + 1);
        
        this.changed.emit();
      }
    );
  }
}
