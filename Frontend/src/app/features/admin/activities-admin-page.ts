import { Component, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpParams } from '@angular/common/http';
import { catchError, map, of, tap } from 'rxjs';
import { API_BASE_URL } from '../../core/config/api-config';

interface AdminActivity {
  id: string;
  villeId: string;
  villeNom: string;
  utilisateurId: string;
  titre: string;
  commentaire?: string;
  type: string;
  dateActivite: string;
  heureDebut?: number;
  dureeHeures?: number;
  verdict: string;
  raisonVerdict: string;
  // Champs de modération
  statutModeration: 'NORMAL' | 'SIGNALE' | 'MASQUE';
  noteAdministrative?: string;
  adminModerateur?: string;
  dateModerationAdmin?: string;
  dateCreation: string;
  dateModification: string;
}

interface PageResponse {
  content: AdminActivity[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

@Component({
  selector: 'app-activities-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  styleUrl: './activities-admin-page.css',
  template: `
    <div class="admin-page">
      <!-- Header -->
      <div class="page-header">
        <div class="header-content">
          <h1 class="page-title">
            <span class="title-icon">📋</span>
            Gestion des Activités Utilisateurs
          </h1>
          <p class="page-subtitle">Visualisation et modération des activités planifiées</p>
        </div>
      </div>

      <!-- Stats Cards -->
      <div class="stats-grid">
        <div class="stat-card">
          <div class="stat-icon">📊</div>
          <div class="stat-content">
            <div class="stat-value">{{ totalActivities() }}</div>
            <div class="stat-label">Total Activités</div>
          </div>
        </div>
        <div class="stat-card stat-normal">
          <div class="stat-icon">✅</div>
          <div class="stat-content">
            <div class="stat-value">{{ statsSignal().normal }}</div>
            <div class="stat-label">Normales</div>
          </div>
        </div>
        <div class="stat-card stat-signale">
          <div class="stat-icon">⚠️</div>
          <div class="stat-content">
            <div class="stat-value">{{ statsSignal().signale }}</div>
            <div class="stat-label">Signalées</div>
          </div>
        </div>
        <div class="stat-card stat-masque">
          <div class="stat-icon">🚫</div>
          <div class="stat-content">
            <div class="stat-value">{{ statsSignal().masque }}</div>
            <div class="stat-label">Masquées</div>
          </div>
        </div>
      </div>

      <!-- Filters -->
      <div class="filters-card">
        <div class="filters-header">
          <h3>🔍 Filtres de recherche</h3>
          <button class="btn-link" (click)="resetFilters()">Réinitialiser</button>
        </div>
        
        <div class="filters-grid">
          <div class="filter-group">
            <label class="filter-label">Recherche</label>
            <input 
              type="text" 
              class="filter-input" 
              placeholder="Titre ou commentaire..."
              [(ngModel)]="filters.search"
              (ngModelChange)="onFilterChange()"
            />
          </div>

          <div class="filter-group">
            <label class="filter-label">Ville</label>
            <input 
              type="text" 
              class="filter-input" 
              placeholder="ID de la ville"
              [(ngModel)]="filters.villeId"
              (ngModelChange)="onFilterChange()"
            />
          </div>

          <div class="filter-group">
            <label class="filter-label">Type d'activité</label>
            <select class="filter-select" [(ngModel)]="filters.type" (ngModelChange)="onFilterChange()">
              <option value="">Tous les types</option>
              <option value="RANDONNEE">🥾 Randonnée</option>
              <option value="VELO">🚴 Vélo</option>
              <option value="COURSE">🏃 Course</option>
              <option value="PIQUE_NIQUE">🧺 Pique-nique</option>
              <option value="PLAGE">🏖️ Plage</option>
              <option value="SPORT_EXTERIEUR">⚽ Sport Extérieur</option>
            </select>
          </div>

          <div class="filter-group">
            <label class="filter-label">Statut de modération</label>
            <select class="filter-select" [(ngModel)]="filters.statut" (ngModelChange)="onFilterChange()">
              <option value="">Tous les statuts</option>
              <option value="NORMAL">✅ Normal</option>
              <option value="SIGNALE">⚠️ Signalé</option>
              <option value="MASQUE">🚫 Masqué</option>
            </select>
          </div>

          <div class="filter-group">
            <label class="filter-label">Date début</label>
            <input 
              type="date" 
              class="filter-input"
              [(ngModel)]="filters.dateDebut"
              (ngModelChange)="onFilterChange()"
            />
          </div>

          <div class="filter-group">
            <label class="filter-label">Date fin</label>
            <input 
              type="date" 
              class="filter-input"
              [(ngModel)]="filters.dateFin"
              (ngModelChange)="onFilterChange()"
            />
          </div>
        </div>
      </div>

      <!-- Loading State -->
      @if (loading()) {
        <div class="loading-card">
          <div class="spinner"></div>
          <p>Chargement des activités...</p>
        </div>
      }

      <!-- Error State -->
      @if (error()) {
        <div class="error-card">
          <div class="error-icon">⚠️</div>
          <div class="error-content">
            <h3>Erreur de chargement</h3>
            <p>{{ error() }}</p>
            <button class="btn-secondary" (click)="loadActivities()">Réessayer</button>
          </div>
        </div>
      }

      <!-- Activities Table -->
      @if (!loading() && !error() && activities().length > 0) {
        <div class="table-card">
          <div class="table-header">
            <h3>📋 Liste des activités ({{ totalActivities() }})</h3>
            <div class="table-actions">
              <select class="sort-select" [(ngModel)]="sortBy" (ngModelChange)="onSortChange()">
                <option value="creeLe">Date de création ↓</option>
                <option value="modifieLe">Date de modification ↓</option>
                <option value="dateActivite">Date d'activité ↓</option>
                <option value="verdict">Verdict</option>
                <option value="typeActivite">Type</option>
              </select>
              <select class="sort-select" [(ngModel)]="sortDir" (ngModelChange)="onSortChange()">
                <option value="desc">Décroissant</option>
                <option value="asc">Croissant</option>
              </select>
            </div>
          </div>

          <div class="table-responsive">
            <table class="activities-table">
              <thead>
                <tr>
                  <th>Ville</th>
                  <th>Titre</th>
                  <th>Type</th>
                  <th>Date</th>
                  <th>Utilisateur</th>
                  <th>Statut</th>
                  <th>Créée le</th>
                  <th class="actions-col">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (activity of activities(); track activity.id) {
                  <tr class="activity-row">
                    <td>
                      <div class="cell-city">
                        <span class="city-icon">📍</span>
                        <div>
                          <div class="city-name">{{ activity.villeNom || 'Ville #' + activity.villeId }}</div>
                          <div class="city-id">ID: {{ activity.villeId }}</div>
                        </div>
                      </div>
                    </td>
                    <td>
                      <div class="cell-title">
                        <div class="title">{{ activity.titre }}</div>
                        @if (activity.commentaire) {
                          <div class="comment">{{ activity.commentaire }}</div>
                        }
                      </div>
                    </td>
                    <td>
                      <span class="badge badge-type">{{ getTypeLabel(activity.type) }}</span>
                    </td>
                    <td>
                      <div class="cell-date">
                        <div class="date">{{ formatDate(activity.dateActivite) }}</div>
                        @if (activity.heureDebut !== null && activity.heureDebut !== undefined) {
                          <div class="time">{{ activity.heureDebut }}h ({{ activity.dureeHeures }}h)</div>
                        }
                      </div>
                    </td>
                    <td>
                      <div class="cell-user">
                        <span class="user-icon">👤</span>
                        <span class="user-id">{{ activity.utilisateurId }}</span>
                      </div>
                    </td>
                    <td>
                      <span class="badge" [class]="'badge-moderation-' + activity.statutModeration.toLowerCase()">
                        {{ getModerationIcon(activity.statutModeration) }} {{ getModerationLabel(activity.statutModeration) }}
                      </span>
                      @if (activity.noteAdministrative) {
                        <div class="note-indicator" title="Contient une note admin">📝</div>
                      }
                    </td>
                    <td>
                      <div class="cell-date">
                        <div class="date">{{ formatDateTime(activity.dateCreation) }}</div>
                      </div>
                    </td>
                    <td class="actions-col">
                      <div class="action-buttons">
                        <button class="btn-icon" (click)="viewActivity(activity)" title="Voir détails">
                          👁️
                        </button>
                        <button class="btn-icon btn-moderate" (click)="moderateActivity(activity)" title="Modérer">
                          🛡️
                        </button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <!-- Pagination -->
          <div class="pagination">
            <button 
              class="btn-pagination" 
              [disabled]="currentPage() === 0"
              (click)="goToPage(currentPage() - 1)"
            >
              ← Précédent
            </button>
            
            <div class="pagination-info">
              Page {{ currentPage() + 1 }} sur {{ totalPages() }}
              <span class="separator">•</span>
              {{ totalActivities() }} activité(s) au total
            </div>
            
            <button 
              class="btn-pagination" 
              [disabled]="currentPage() >= totalPages() - 1"
              (click)="goToPage(currentPage() + 1)"
            >
              Suivant →
            </button>
          </div>
        </div>
      }

      <!-- Empty State -->
      @if (!loading() && !error() && activities().length === 0) {
        <div class="empty-card">
          <div class="empty-icon">📭</div>
          <h3>Aucune activité trouvée</h3>
          <p>Aucune activité ne correspond à vos critères de recherche.</p>
          <button class="btn-primary" (click)="resetFilters()">Réinitialiser les filtres</button>
        </div>
      }
    </div>

    <!-- Modal View/Moderate -->
    @if (showModal()) {
      <div class="modal-overlay" (click)="closeModal()">
        <div class="modal-container" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>
              @if (modalMode() === 'view') {
                👁️ Détails de l'activité
              } @else {
                🛡️ Modération de l'activité
              }
            </h2>
            <button class="btn-close" (click)="closeModal()">✕</button>
          </div>

          <div class="modal-body">
            @if (modalMode() === 'view' && selectedActivity()) {
              <div class="detail-grid">
                <div class="detail-item">
                  <label>Ville</label>
                  <div>{{ selectedActivity()!.villeNom || 'Ville #' + selectedActivity()!.villeId }}</div>
                </div>
                <div class="detail-item">
                  <label>Utilisateur</label>
                  <div>{{ selectedActivity()!.utilisateurId }}</div>
                </div>
                <div class="detail-item">
                  <label>Titre</label>
                  <div>{{ selectedActivity()!.titre }}</div>
                </div>
                <div class="detail-item">
                  <label>Type</label>
                  <div>{{ getTypeLabel(selectedActivity()!.type) }}</div>
                </div>
                <div class="detail-item">
                  <label>Date</label>
                  <div>{{ formatDate(selectedActivity()!.dateActivite) }}</div>
                </div>
                <div class="detail-item">
                  <label>Verdict Météo</label>
                  <div>
                    <span class="badge" [class]="'badge-verdict-' + selectedActivity()!.verdict.toLowerCase()">
                      {{ getVerdictIcon(selectedActivity()!.verdict) }} {{ getVerdictLabel(selectedActivity()!.verdict) }}
                    </span>
                  </div>
                </div>
                <div class="detail-item full-width">
                  <label>Raison du verdict</label>
                  <div>{{ selectedActivity()!.raisonVerdict }}</div>
                </div>
                @if (selectedActivity()!.commentaire) {
                  <div class="detail-item full-width">
                    <label>Commentaire utilisateur</label>
                    <div class="user-comment">{{ selectedActivity()!.commentaire }}</div>
                  </div>
                }
                
                <!-- Modération Section -->
                <div class="detail-item full-width moderation-section">
                  <label>🛡️ Statut de Modération</label>
                  <div>
                    <span class="badge badge-large" [class]="'badge-moderation-' + selectedActivity()!.statutModeration.toLowerCase()">
                      {{ getModerationIcon(selectedActivity()!.statutModeration) }} {{ getModerationLabel(selectedActivity()!.statutModeration) }}
                    </span>
                  </div>
                </div>
                
                @if (selectedActivity()!.noteAdministrative) {
                  <div class="detail-item full-width admin-note">
                    <label>📝 Note Administrative</label>
                    <div class="note-content">{{ selectedActivity()!.noteAdministrative }}</div>
                    @if (selectedActivity()!.adminModerateur) {
                      <div class="note-meta">
                        Par {{ selectedActivity()!.adminModerateur }} 
                        le {{ formatDateTime(selectedActivity()!.dateModerationAdmin!) }}
                      </div>
                    }
                  </div>
                }
                
                <div class="detail-item">
                  <label>Créée le</label>
                  <div>{{ formatDateTime(selectedActivity()!.dateCreation) }}</div>
                </div>
                <div class="detail-item">
                  <label>Modifiée le</label>
                  <div>{{ formatDateTime(selectedActivity()!.dateModification) }}</div>
                </div>
              </div>
            } @else if (modalMode() === 'moderate') {
              <form class="moderation-form">
                <div class="form-group">
                  <label class="form-label">Statut de modération <span class="required">*</span></label>
                  <div class="radio-group">
                    <label class="radio-option">
                      <input type="radio" name="statut" value="NORMAL" [(ngModel)]="moderationData.statutModeration" />
                      <span class="radio-label">
                        <span class="radio-icon">✅</span>
                        <div>
                          <div class="radio-title">Normal</div>
                          <div class="radio-desc">Activité conforme, visible publiquement</div>
                        </div>
                      </span>
                    </label>
                    
                    <label class="radio-option">
                      <input type="radio" name="statut" value="SIGNALE" [(ngModel)]="moderationData.statutModeration" />
                      <span class="radio-label">
                        <span class="radio-icon">⚠️</span>
                        <div>
                          <div class="radio-title">Signalé</div>
                          <div class="radio-desc">Nécessite une révision (toujours visible)</div>
                        </div>
                      </span>
                    </label>
                    
                    <label class="radio-option">
                      <input type="radio" name="statut" value="MASQUE" [(ngModel)]="moderationData.statutModeration" />
                      <span class="radio-label">
                        <span class="radio-icon">🚫</span>
                        <div>
                          <div class="radio-title">Masqué</div>
                          <div class="radio-desc">Contenu inapproprié, non visible publiquement</div>
                        </div>
                      </span>
                    </label>
                  </div>
                </div>

                <div class="form-group">
                  <label class="form-label">Note administrative</label>
                  <textarea 
                    class="form-textarea"
                    [(ngModel)]="moderationData.noteAdministrative"
                    name="noteAdmin"
                    rows="4"
                    placeholder="Raison de la modération, contexte, actions à prendre..."
                    maxlength="500"
                  ></textarea>
                  <div class="char-count">{{ moderationData.noteAdministrative?.length || 0 }} / 500</div>
                </div>

                <div class="alert alert-info">
                  <strong>ℹ️ Important :</strong> La modération n'affecte pas le contenu de l'activité créée par l'utilisateur. 
                  Elle permet uniquement de marquer son statut et d'ajouter des notes internes.
                </div>
              </form>
            }
          </div>

          <div class="modal-footer">
            @if (modalMode() === 'view') {
              <button class="btn-secondary" (click)="closeModal()">Fermer</button>
              <button class="btn-primary" (click)="moderateActivity(selectedActivity()!)">
                🛡️ Modérer
              </button>
            } @else {
              <button class="btn-secondary" (click)="closeModal()">Annuler</button>
              <button class="btn-primary" (click)="saveModeration()" [disabled]="saving()">
                @if (saving()) {
                  <span class="spinner-small"></span>
                }
                Enregistrer la modération
              </button>
            }
          </div>
        </div>
      </div>
    }
  `
})
export class ActivitiesAdminPage {
  private http = inject(HttpClient);
  private apiUrl = API_BASE_URL;

  // Signals
  protected activities = signal<AdminActivity[]>([]);
  protected loading = signal(false);
  protected error = signal<string | null>(null);
  protected totalActivities = signal(0);
  protected totalPages = signal(0);
  protected currentPage = signal(0);
  protected pageSize = 10;

  protected showModal = signal(false);
  protected modalMode = signal<'view' | 'moderate'>('view');
  protected selectedActivity = signal<AdminActivity | null>(null);
  protected saving = signal(false);

  // Filters
  protected filters = {
    search: '',
    villeId: '',
    type: '',
    statut: '', // Changed from verdict to statut
    dateDebut: '',
    dateFin: ''
  };

  protected sortBy = 'creeLe';
  protected sortDir = 'desc';

  // Moderation data
  protected moderationData: any = this.getEmptyModerationData();

  // Stats
  protected statsSignal = computed(() => {
    const acts = this.activities();
    return {
      normal: acts.filter(a => a.statutModeration === 'NORMAL').length,
      signale: acts.filter(a => a.statutModeration === 'SIGNALE').length,
      masque: acts.filter(a => a.statutModeration === 'MASQUE').length
    };
  });

  constructor() {
    this.loadActivities();
  }

  protected loadActivities(): void {
    this.loading.set(true);
    this.error.set(null);

    let params = new HttpParams()
      .set('page', this.currentPage())
      .set('size', this.pageSize)
      .set('sortBy', this.sortBy)
      .set('sortDir', this.sortDir);

    if (this.filters.search) params = params.set('search', this.filters.search);
    if (this.filters.villeId) params = params.set('villeId', this.filters.villeId);
    if (this.filters.type) params = params.set('type', this.filters.type);
    if (this.filters.statut) params = params.set('statutModeration', this.filters.statut); // Changed
    if (this.filters.dateDebut) params = params.set('dateDebut', this.filters.dateDebut);
    if (this.filters.dateFin) params = params.set('dateFin', this.filters.dateFin);

    this.http.get<PageResponse>(`${this.apiUrl}/api/admin/activities`, { params }).pipe(
      tap(response => {
        this.activities.set(response.content);
        this.totalActivities.set(response.totalElements);
        this.totalPages.set(response.totalPages);
        this.loading.set(false);
      }),
      catchError(err => {
        this.error.set('Erreur lors du chargement des activités: ' + (err.error?.message || err.message));
        this.loading.set(false);
        return of(null);
      })
    ).subscribe();
  }

  protected onFilterChange(): void {
    this.currentPage.set(0);
    this.loadActivities();
  }

  protected onSortChange(): void {
    this.loadActivities();
  }

  protected resetFilters(): void {
    this.filters = {
      search: '',
      villeId: '',
      type: '',
      statut: '', // Changed from verdict
      dateDebut: '',
      dateFin: ''
    };
    this.sortBy = 'creeLe';
    this.sortDir = 'desc';
    this.currentPage.set(0);
    this.loadActivities();
  }

  protected goToPage(page: number): void {
    this.currentPage.set(page);
    this.loadActivities();
  }

  protected viewActivity(activity: AdminActivity): void {
    this.selectedActivity.set(activity);
    this.modalMode.set('view');
    this.showModal.set(true);
  }

  protected moderateActivity(activity: AdminActivity): void {
    this.selectedActivity.set(activity);
    this.moderationData = {
      statutModeration: activity.statutModeration || 'NORMAL',
      noteAdministrative: activity.noteAdministrative || ''
    };
    this.modalMode.set('moderate');
    this.showModal.set(true);
  }

  protected closeModal(): void {
    this.showModal.set(false);
    this.selectedActivity.set(null);
    this.moderationData = this.getEmptyModerationData();
  }

  protected saveModeration(): void {
    this.saving.set(true);
    const activity = this.selectedActivity();
    if (!activity) return;

    this.http.put(`${this.apiUrl}/api/admin/activities/${activity.id}/moderate`, this.moderationData).pipe(
      tap(() => {
        this.saving.set(false);
        this.closeModal();
        this.loadActivities();
      }),
      catchError(err => {
        this.saving.set(false);
        alert('Erreur: ' + (err.error?.message || err.message));
        return of(null);
      })
    ).subscribe();
  }

  private getEmptyModerationData(): any {
    return {
      statutModeration: 'NORMAL',
      noteAdministrative: ''
    };
  }

  // Helper methods
  protected getTypeLabel(type: string): string {
    const types: Record<string, string> = {
      'RANDONNEE': '🥾 Randonnée',
      'VELO': '🚴 Vélo',
      'COURSE': '🏃 Course',
      'PIQUE_NIQUE': '🧺 Pique-nique',
      'PLAGE': '🏖️ Plage',
      'SPORT_EXTERIEUR': '⚽ Sport Extérieur'
    };
    return types[type] || type;
  }

  protected getVerdictLabel(verdict: string): string {
    const verdicts: Record<string, string> = {
      'FAVORABLE': 'Favorable',
      'MODERE': 'Modéré',
      'DEFAVORABLE': 'Défavorable'
    };
    return verdicts[verdict] || verdict;
  }

  protected getVerdictIcon(verdict: string): string {
    const icons: Record<string, string> = {
      'FAVORABLE': '✅',
      'MODERE': '⚠️',
      'DEFAVORABLE': '❌'
    };
    return icons[verdict] || '•';
  }

  protected getModerationLabel(statut: string): string {
    const labels: Record<string, string> = {
      'NORMAL': 'Normal',
      'SIGNALE': 'Signalé',
      'MASQUE': 'Masqué'
    };
    return labels[statut] || statut;
  }

  protected getModerationIcon(statut: string): string {
    const icons: Record<string, string> = {
      'NORMAL': '✅',
      'SIGNALE': '⚠️',
      'MASQUE': '🚫'
    };
    return icons[statut] || '•';
  }

  protected formatDate(date: string): string {
    return new Date(date).toLocaleDateString('fr-FR', { 
      year: 'numeric', 
      month: 'long', 
      day: 'numeric' 
    });
  }

  protected formatDateTime(date: string): string {
    return new Date(date).toLocaleString('fr-FR', { 
      year: 'numeric', 
      month: 'short', 
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
  }
}

