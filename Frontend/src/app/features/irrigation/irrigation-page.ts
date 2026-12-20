import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { of } from 'rxjs';
import { SESSION } from '../../core/session/session-provider';
import { IrrigationApi } from './data/irrigation-api';
import { remoteContent } from '../../shared/data/remote-content';
import { ContentState } from '../../shared/ui/content-state';
import { KeycloakService } from '../../core/auth/keycloak-service';
import { AUTH_MODE } from '../../core/config/api-config';

@Component({
  imports: [ContentState, RouterLink],
  template: `
    <h1 class="page-title">Irrigation</h1>
    
    @if (session().role === 'visitor') {
      <!-- Visiteur : présentation + catalogue cultures + CTA connexion -->
      <div class="section-stack">
        <div class="card">
          <h2>Aide à la décision d'irrigation solaire</h2>
          <p>
            SkyCast Irrigation vous accompagne dans la gestion de vos parcelles agricoles :
            calcul des bilans hydriques, recommandations d'irrigation, suivi des restrictions.
          </p>
        </div>

        <div class="card">
          <h3>Catalogue des cultures</h3>
          <app-content-state
            [status]="culturesState().status"
            emptyMessage="Aucune culture disponible."
            (retry)="culturesContent.retry()"
          >
            @if (culturesState().status === 'success') {
              <table class="chart-grid">
                <thead>
                  <tr>
                    <th>Culture</th>
                    <th>Kc initial</th>
                    <th>Kc milieu</th>
                    <th>Kc fin</th>
                    <th>Profondeur racines (m)</th>
                    <th>Durée cycle (j)</th>
                  </tr>
                </thead>
                <tbody>
                  @for (culture of culturesState().value; track culture.id) {
                    <tr>
                      <td><strong>{{ culture.nom }}</strong></td>
                      <td>{{ culture.kcInitial }}</td>
                      <td>{{ culture.kcMilieu }}</td>
                      <td>{{ culture.kcFin }}</td>
                      <td>{{ culture.profondeurRacinesM }}</td>
                      <td>{{ culture.dureeInitialeJ + culture.dureeDevJ + culture.dureeMilieuJ + culture.dureeFinJ }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            }
          </app-content-state>
        </div>

        <div class="card" style="text-align: center;">
          <p><strong>Connectez-vous pour gérer vos parcelles</strong></p>
          @if (authMode === 'keycloak') {
            <button class="button" type="button" (click)="keycloak.login()">
              Se connecter
            </button>
          } @else {
            <p class="muted">Mode démo : utilisez le sélecteur de profil en haut à droite</p>
          }
        </div>
      </div>
    }

    @if (session().role === 'user') {
      <!-- Utilisateur : liste parcelles (simplifiée) -->
      <div class="section-stack">
        <div class="card">
          <h2>Mes parcelles</h2>
          <app-content-state
            [status]="parcellesState().status"
            emptyMessage="Aucune parcelle. Créez votre première parcelle pour commencer."
            (retry)="parcellesContent.retry()"
          >
            @if (parcellesState().status === 'success' && parcellesState().value) {
              @for (parcelle of parcellesState().value; track parcelle.id) {
                <div class="card" style="margin-bottom: 1rem;">
                  <h3>{{ parcelle.nom }}</h3>
                  <p class="muted">{{ parcelle.cultureNom }} · Ville {{ parcelle.villeId }} · {{ parcelle.statut }}</p>
                  @if (parcelle.dernierBilan) {
                    <p>
                      Réserve : <strong>{{ parcelle.dernierBilan.reserveMm }} mm</strong> ({{ parcelle.dernierBilan.tauxRemplissage }}%)
                      @if (parcelle.dernierBilan.reserveMm < parcelle.seuilMm) {
                        <span class="error-text">⚠️ Sous le seuil</span>
                      }
                    </p>
                    <progress [value]="parcelle.dernierBilan.tauxRemplissage" max="100"></progress>
                  }
                </div>
              }
            }
          </app-content-state>
        </div>
      </div>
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
    progress {
      width: 100%;
      height: 1.5rem;
    }
    table {
      width: 100%;
      border-collapse: collapse;
    }
    th, td {
      padding: 0.5rem;
      text-align: left;
      border-bottom: 1px solid var(--border);
    }
  `,
})
export class IrrigationPage {
  protected readonly session = inject(SESSION).current;
  protected readonly authMode = AUTH_MODE;
  protected readonly keycloak = inject(KeycloakService);
  private readonly api = inject(IrrigationApi);

  // Chargement des cultures (visiteur + admin)
  protected readonly culturesContent = remoteContent(
    signal(null),
    () => this.api.getCultures(),
  );
  protected readonly culturesState = this.culturesContent.state;

  // Chargement des parcelles (user)
  protected readonly parcellesContent = remoteContent(
    computed(() => this.session().role === 'user' ? Date.now() : null),
    (key) => key ? this.api.getParcelles() : of(null),
  );
  protected readonly parcellesState = this.parcellesContent.state;
}
