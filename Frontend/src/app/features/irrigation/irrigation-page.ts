import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { of } from 'rxjs';
import { SESSION } from '../../core/session/session-provider';
import { IrrigationApi } from './data/irrigation-api';
import { remoteContent } from '../../shared/data/remote-content';
import { ContentState } from '../../shared/ui/content-state';
import { KeycloakService } from '../../core/auth/keycloak-service';
import { AUTH_MODE } from '../../core/config/api-config';
import { ParcelleForm } from './parcelle-form';
import { ParcelleDetail } from './parcelle-detail';
import { Parcelle } from './data/irrigation-models';
import { Modal } from '../../shared/ui/modal';
import { FormAction } from '../../shared/ui/form-action';

@Component({
  imports: [ContentState, RouterLink, ParcelleForm, ParcelleDetail, Modal],
  template: `
    <h1 class="page-title">Irrigation</h1>
    
    @if (session().role === 'visitor') {
      <!-- Visiteur : présentation + catalogue cultures + CTA connexion -->
      <div class="section-stack">
        <!-- Présentation -->
        <div class="card hero-card">
          <h2>🌾 Aide à la décision d'irrigation solaire</h2>
          <p class="hero-description">
            SkyCast Irrigation vous accompagne dans la gestion de vos parcelles agricoles :
            calcul des bilans hydriques, recommandations d'irrigation et suivi des restrictions en temps réel.
          </p>
          <div class="features-grid">
            <div class="feature-item">
              <span class="feature-icon">💧</span>
              <div>
                <strong>Bilan hydrique</strong>
                <p class="muted">Suivi précis de vos réserves en eau</p>
              </div>
            </div>
            <div class="feature-item">
              <span class="feature-icon">📊</span>
              <div>
                <strong>Recommandations</strong>
                <p class="muted">Décisions d'irrigation personnalisées</p>
              </div>
            </div>
            <div class="feature-item">
              <span class="feature-icon">⚠️</span>
              <div>
                <strong>Alertes</strong>
                <p class="muted">Notifications des restrictions d'eau</p>
              </div>
            </div>
          </div>
        </div>

        <!-- Catalogue des cultures -->
        <div class="card">
          <h3>📚 Catalogue des cultures</h3>
          <p class="muted" style="margin-bottom: 1.5rem;">
            Découvrez les caractéristiques des cultures prises en charge par notre système
          </p>
          <app-content-state
            [status]="culturesState().status"
            emptyMessage="Aucune culture disponible."
            (retry)="culturesContent.retry()"
          >
            @if (culturesState().status === 'success' && culturesState().value) {
              <div class="cultures-grid">
                @for (culture of culturesState().value; track culture.id) {
                  <div class="culture-card">
                    <h4 class="culture-name">{{ culture.nom }}</h4>
                    <div class="culture-details">
                      <div class="culture-row">
                        <span class="label">Kc initial</span>
                        <span class="value">{{ culture.kcInitial }}</span>
                      </div>
                      <div class="culture-row">
                        <span class="label">Kc milieu</span>
                        <span class="value">{{ culture.kcMilieu }}</span>
                      </div>
                      <div class="culture-row">
                        <span class="label">Kc fin</span>
                        <span class="value">{{ culture.kcFin }}</span>
                      </div>
                      <div class="culture-row">
                        <span class="label">Profondeur racines</span>
                        <span class="value">{{ culture.profondeurRacinesM }} m</span>
                      </div>
                      <div class="culture-row highlight">
                        <span class="label">Durée cycle</span>
                        <span class="value"><strong>{{ culture.dureeInitialeJ + culture.dureeDevJ + culture.dureeMilieuJ + culture.dureeFinJ }} jours</strong></span>
                      </div>
                    </div>
                  </div>
                }
              </div>
            }
          </app-content-state>
        </div>

        <!-- CTA Connexion -->
        <div class="card cta-card">
          <div class="cta-content">
            <h3>🚀 Prêt à optimiser votre irrigation ?</h3>
            <p class="muted">Connectez-vous pour gérer vos parcelles et recevoir des recommandations personnalisées</p>
            @if (authMode === 'keycloak') {
              <button class="button button-primary" type="button" (click)="keycloak.login()">
                Se connecter
              </button>
            } @else {
              <div class="demo-notice">
                <span class="muted">💡 Mode démo actif</span>
                <p class="muted" style="margin-top: 0.5rem;">Utilisez le sélecteur de profil en haut à droite pour tester l'application</p>
              </div>
            }
          </div>
        </div>
      </div>
    }

    @if (session().role === 'user') {
      <!-- Utilisateur : gestion complète des parcelles -->
      <div class="section-stack">
        @if (selectedParcelle()) {
          <!-- Détail d'une parcelle -->
          <app-parcelle-detail 
            [parcelle]="selectedParcelle()!" 
            (close)="selectedParcelle.set(null); refreshParcelles()"
            (changed)="refreshParcelles()" />
        } @else if (showParcelleForm()) {
          <!-- Formulaire ajout/modification parcelle -->
          <div class="card">
            <h2>{{ parcelleToEdit() ? 'Modifier la parcelle' : 'Nouvelle parcelle' }}</h2>
            <app-parcelle-form 
              [parcelle]="parcelleToEdit()"
              [cultures]="culturesState().value ?? []"
              (saved)="onParcelleSaved()"
              (cancel)="showParcelleForm.set(false); parcelleToEdit.set(null)" />
          </div>
        } @else {
          <!-- Liste des parcelles -->
          <div class="card">
            <div class="heading-row">
              <h2>Mes parcelles</h2>
              <button type="button" class="button" (click)="showParcelleForm.set(true)">
                Nouvelle parcelle
              </button>
            </div>
            
            <app-content-state
              [status]="parcellesState().status"
              emptyMessage="Aucune parcelle. Créez votre première parcelle pour commencer."
              (retry)="parcellesContent.retry()"
            >
              @if (parcellesState().status === 'success' && parcellesState().value) {
                <div class="parcelles-grid">
                  @for (parcelle of parcellesState().value; track parcelle.id) {
                    <div class="card parcelle-card" [class.sous-seuil]="parcelle.dernierBilan && parcelle.dernierBilan.reserveMm < parcelle.seuilMm">
                      <div class="heading-row">
                        <h3>{{ parcelle.nom }}</h3>
                        <span class="badge" [class.badge-success]="parcelle.statut === 'ACTIVE'">
                          {{ parcelle.statut }}
                        </span>
                      </div>
                      
                      <p class="muted">
                        {{ parcelle.cultureNom }} · {{ parcelle.surfaceHa }} ha · 
                        Stade {{ parcelle.stade }}
                      </p>
                      
                      @if (parcelle.dernierBilan) {
                        <div style="margin-top: 0.5rem;">
                          <p>
                            Réserve : <strong>{{ parcelle.dernierBilan.reserveMm }} mm</strong> 
                            ({{ parcelle.dernierBilan.tauxRemplissage }}%)
                            @if (parcelle.dernierBilan.reserveMm < parcelle.seuilMm) {
                              <span class="error-text">⚠️ Sous le seuil</span>
                            }
                          </p>
                          <progress [value]="parcelle.dernierBilan.tauxRemplissage" max="100"></progress>
                          <p class="muted">Autonomie : {{ parcelle.dernierBilan.autonomieJours }} jours</p>
                        </div>
                      } @else {
                        <p class="muted" style="margin-top: 0.5rem;">Aucun bilan calculé</p>
                      }
                      
                      <div class="form-buttons" style="margin-top: 1rem;">
                        <button type="button" class="button" (click)="selectedParcelle.set(parcelle)">
                          Voir le détail
                        </button>
                        @if (parcelle.statut === 'ACTIVE') {
                          <button type="button" class="button button-secondary" 
                            (click)="editParcelle(parcelle)">
                            Modifier
                          </button>
                          <button type="button" class="button button-secondary destructive" #deleteBtn
                            [disabled]="deleteAction.busy()"
                            (click)="confirmDeleteParcelle(parcelle, confirmModal, deleteBtn)">
                            Supprimer
                          </button>
                        }
                      </div>
                    </div>
                  }
                </div>
              }
            </app-content-state>
          </div>
        }
      </div>

      <!-- Modal confirmation suppression parcelle -->
      <app-modal #confirmModal label="Confirmer la suppression" closeLabel="Annuler" (closed)="parcelleToDelete.set(null)">
        @if (parcelleToDelete()) {
          <p>Supprimer la parcelle « {{ parcelleToDelete()!.nom }} » ?</p>
          @if (deleteAction.error()) {
            <p role="alert" class="error-text">{{ deleteAction.error() }}</p>
          }
          <button type="button" class="button destructive" [disabled]="deleteAction.busy()"
            (click)="deleteParcelle(confirmModal)">
            Confirmer la suppression
          </button>
        }
      </app-modal>
    }

    @if (session().role === 'admin') {
      <!-- Admin : catalogue + lien admin -->
      <div class="section-stack">
        <div class="card">
          <h2>Catalogue des cultures</h2>
          <app-content-state
            [status]="culturesState().status"
            (retry)="culturesContent.retry()"
          >
            @if (culturesState().status === 'success') {
              <p class="muted">{{ culturesState().value?.length ?? 0 }} cultures disponibles</p>
            }
          </app-content-state>
        </div>

        <div class="card" style="text-align: center;">
          <p><strong>L'espace Irrigation d'administration est disponible dans Administration</strong></p>
          <a class="button" routerLink="/administration/irrigation">
            Accéder à l'administration Irrigation
          </a>
        </div>
      </div>
    }
  `,
  styles: `
    /* Styles de base */
    progress {
      width: 100%;
      height: 1.5rem;
    }

    /* Hero card - Présentation */
    .hero-card {
      background: linear-gradient(135deg, var(--surface) 0%, color-mix(in srgb, var(--primary) 10%, var(--surface)) 100%);
      border-left: 4px solid var(--primary);
    }
    .hero-card h2 {
      margin-bottom: 1rem;
      color: var(--primary);
    }
    .hero-description {
      font-size: 1.1rem;
      line-height: 1.6;
      margin-bottom: 1.5rem;
    }

    /* Features grid */
    .features-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(15rem, 1fr));
      gap: 1rem;
      margin-top: 1.5rem;
    }
    .feature-item {
      display: flex;
      align-items: flex-start;
      gap: 0.75rem;
      padding: 1rem;
      background: var(--background);
      border-radius: 0.5rem;
      border: 1px solid var(--line);
    }
    .feature-icon {
      font-size: 1.75rem;
      flex-shrink: 0;
    }
    .feature-item strong {
      display: block;
      margin-bottom: 0.25rem;
    }
    .feature-item p {
      margin: 0;
      font-size: 0.9rem;
    }

    /* Cultures grid */
    .cultures-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(16rem, 1fr));
      gap: 1rem;
    }
    .culture-card {
      background: var(--surface);
      border: 1px solid var(--line);
      border-radius: 0.5rem;
      padding: 1.25rem;
      transition: transform 0.2s, box-shadow 0.2s;
    }
    .culture-card:hover {
      transform: translateY(-2px);
      box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
      border-color: var(--primary);
    }
    .culture-name {
      margin: 0 0 1rem 0;
      font-size: 1.25rem;
      color: var(--primary);
      border-bottom: 2px solid var(--line);
      padding-bottom: 0.5rem;
    }
    .culture-details {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
    }
    .culture-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 0.4rem 0;
    }
    .culture-row.highlight {
      background: color-mix(in srgb, var(--primary) 10%, transparent);
      padding: 0.6rem;
      margin: 0.5rem -0.5rem 0;
      border-radius: 0.25rem;
    }
    .culture-row .label {
      font-size: 0.9rem;
      color: var(--text-muted);
    }
    .culture-row .value {
      font-weight: 500;
      color: var(--text);
    }

    /* CTA Card */
    .cta-card {
      background: linear-gradient(135deg, var(--primary) 0%, color-mix(in srgb, var(--primary) 80%, #000) 100%);
      color: white;
      text-align: center;
      border: none;
    }
    .cta-card h3 {
      color: white;
      margin-bottom: 0.5rem;
    }
    .cta-card .muted {
      color: rgba(255, 255, 255, 0.9);
      margin-bottom: 1.5rem;
    }
    .cta-content {
      max-width: 36rem;
      margin: 0 auto;
    }
    .button-primary {
      background: white;
      color: var(--primary);
      font-weight: 600;
      padding: 0.75rem 2rem;
      font-size: 1.05rem;
    }
    .button-primary:hover:not(:disabled) {
      background: color-mix(in srgb, white 90%, var(--primary));
      transform: translateY(-1px);
      box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
    }
    .demo-notice {
      background: rgba(255, 255, 255, 0.15);
      padding: 1rem;
      border-radius: 0.5rem;
      border: 1px solid rgba(255, 255, 255, 0.3);
    }
    .demo-notice .muted {
      color: white;
      margin: 0;
    }

    /* Parcelles grid (pour utilisateur connecté) */
    .parcelles-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(20rem, 1fr));
      gap: 1rem;
      margin-top: 1rem;
    }
    .parcelle-card {
      position: relative;
    }
    .parcelle-card.sous-seuil {
      border-left: 4px solid var(--danger);
    }
    .form-buttons {
      display: flex;
      gap: 0.5rem;
      flex-wrap: wrap;
    }
    .destructive:not(:disabled) {
      color: var(--danger);
    }
    .badge {
      display: inline-block;
      padding: 0.25rem 0.75rem;
      border-radius: 1rem;
      font-weight: bold;
      font-size: 0.85rem;
    }
    .badge-success {
      background: color-mix(in srgb, #4faa7b 24%, var(--surface));
      color: var(--text);
    }

    /* Responsive */
    @media (max-width: 48rem) {
      .features-grid {
        grid-template-columns: 1fr;
      }
      .cultures-grid {
        grid-template-columns: 1fr;
      }
      .hero-description {
        font-size: 1rem;
      }
    }
  `,
})
export class IrrigationPage {
  protected readonly session = inject(SESSION).current;
  protected readonly authMode = AUTH_MODE;
  protected readonly keycloak = inject(KeycloakService);
  private readonly api = inject(IrrigationApi);

  // Signaux pour la gestion de l'interface utilisateur
  protected readonly showParcelleForm = signal(false);
  protected readonly parcelleToEdit = signal<Parcelle | null>(null);
  protected readonly parcelleToDelete = signal<Parcelle | null>(null);
  protected readonly selectedParcelle = signal<Parcelle | null>(null);
  protected readonly deleteAction = new FormAction();

  // Trigger pour rafraîchir les parcelles
  private readonly parcellesRefresh = signal(0);

  // Chargement des cultures (visiteur + admin)
  protected readonly culturesContent = remoteContent(
    signal(null),
    () => this.api.getCultures(),
  );
  protected readonly culturesState = this.culturesContent.state;

  // Chargement des parcelles (user)
  protected readonly parcellesContent = remoteContent(
    computed(() => this.session().role === 'user' ? this.parcellesRefresh() : null),
    (key) => key !== null ? this.api.getParcelles() : of(null),
  );
  protected readonly parcellesState = this.parcellesContent.state;

  protected editParcelle(parcelle: Parcelle): void {
    if (parcelle.statut !== 'ACTIVE') {
      return; // Ne pas permettre l'édition des parcelles terminées
    }
    this.parcelleToEdit.set(parcelle);
    this.showParcelleForm.set(true);
  }

  protected onParcelleSaved(): void {
    this.showParcelleForm.set(false);
    this.parcelleToEdit.set(null);
    this.refreshParcelles();
  }

  protected confirmDeleteParcelle(parcelle: Parcelle, modal: Modal, trigger: HTMLElement): void {
    this.parcelleToDelete.set(parcelle);
    this.deleteAction.error.set('');
    modal.show(trigger);
  }

  protected deleteParcelle(modal: Modal): void {
    const parcelle = this.parcelleToDelete();
    if (!parcelle) return;

    this.deleteAction.run(
      this.api.deleteParcelle(parcelle.id),
      () => {
        modal.close();
        this.parcelleToDelete.set(null);
        this.refreshParcelles();
      }
    );
  }

  protected refreshParcelles(): void {
    this.parcellesRefresh.update(v => v + 1);
  }
}
