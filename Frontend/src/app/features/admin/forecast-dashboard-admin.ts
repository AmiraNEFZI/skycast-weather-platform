import { Component, computed, inject, signal, effect } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminApiService, AdminStatistics } from '../../core/api/admin-api.service';
import { interval } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

interface StatCard {
  title: string;
  value: string | number;
  icon: string;
  color: string;
  trend?: string;
}

@Component({
  selector: 'app-forecast-dashboard-admin',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="admin-dashboard">
      @if (loading() && !statistics()) {
        <div class="loading-state">
          <div class="spinner"></div>
          <p>Chargement des statistiques...</p>
        </div>
      } @else if (error()) {
        <div class="error-state">
          <p class="error-message">{{ error() }}</p>
          <button class="btn-retry" (click)="refresh()">🔄 Réessayer</button>
        </div>
      } @else {
        <div class="dashboard-header">
          <div>
            <h1>📊 Dashboard Prévisions (MS3)</h1>
            <p class="subtitle">Vue d'ensemble de votre microservice</p>
            <p class="last-update">Mis à jour à {{ lastUpdate().toLocaleTimeString() }}</p>
          </div>
          <button class="btn-refresh" (click)="refresh()" [disabled]="loading()">
            🔄 {{ loading() ? 'Actualisation...' : 'Actualiser' }}
          </button>
        </div>

        <div class="stats-grid">
          @for (stat of stats(); track stat.title) {
            <div class="stat-card" [style.border-left-color]="stat.color">
              <div class="stat-icon" [style.background]="stat.color + '20'">
                {{ stat.icon }}
              </div>
              <div class="stat-content">
                <h3>{{ stat.title }}</h3>
                <div class="stat-value">{{ stat.value }}</div>
                @if (stat.trend) {
                  <div class="stat-trend">{{ stat.trend }}</div>
                }
              </div>
            </div>
          }
        </div>

        <div class="charts-grid">
          <div class="chart-card">
            <h3>📊 Activités par type</h3>
            <div class="chart-placeholder">
              @if (activitiesByType().length > 0) {
                @for (item of activitiesByType(); track item.type) {
                  <div class="city-row">
                    <span class="city-name">{{ item.type }}</span>
                    <div class="city-bar">
                      <div class="bar-fill" [style.width.%]="(item.count / statistics()!.totaux.activites) * 100"></div>
                    </div>
                    <span class="city-count">{{ item.count }} activités</span>
                  </div>
                }
              } @else {
                <p class="empty-state">Aucune activité planifiée</p>
              }
            </div>
          </div>

          <div class="chart-card">
            <h3>⚠️ Échecs de synchronisation récents</h3>
            <div class="sync-list">
              @if (recentSyncs().length > 0) {
                @for (sync of recentSyncs(); track sync.id) {
                  <div class="sync-item error">
                    <div class="sync-icon">❌</div>
                    <div class="sync-info">
                      <div class="sync-city">{{ sync.villeNom || sync.villeId }}</div>
                      <div class="sync-time">{{ formatDate(sync.dateDebut) }}</div>
                      @if (sync.messageErreur) {
                        <div class="sync-error">{{ sync.messageErreur }}</div>
                      }
                    </div>
                    <div class="sync-status">Échec</div>
                  </div>
                }
              } @else {
                <p class="empty-state success">✅ Toutes les synchronisations ont réussi</p>
              }
            </div>
          </div>
        </div>

        <div class="actions-grid">
          <div class="action-card">
            <h3>🔄 Actions rapides</h3>
            <div class="action-buttons">
              <button class="action-btn" (click)="syncAll()">
                <span class="action-icon">🌍</span>
                <span>Synchroniser toutes les villes</span>
              </button>
              <button class="action-btn" (click)="refresh()">
                <span class="action-icon">🔄</span>
                <span>Actualiser les données</span>
              </button>
              <button class="action-btn" (click)="exportData()">
                <span class="action-icon">📥</span>
                <span>Exporter les données</span>
              </button>
              <button class="action-btn" (click)="viewLogs()">
                <span class="action-icon">📋</span>
                <span>Voir les logs</span>
              </button>
            </div>
          </div>

          <div class="action-card">
            <h3>⚙️ Configuration</h3>
            <div class="config-info">
              <div class="config-item">
                <span class="config-label">Service:</span>
                <span class="config-value">forecast-service</span>
              </div>
              <div class="config-item">
                <span class="config-label">Port:</span>
                <span class="config-value">8033</span>
              </div>
              <div class="config-item">
                <span class="config-label">Base de données:</span>
                <span class="config-value">MongoDB</span>
              </div>
              <div class="config-item">
                <span class="config-label">Configs actives:</span>
                <span class="config-value">{{ statistics()?.totaux.configurationsActives || 0 }}</span>
              </div>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: `
    .admin-dashboard {
      padding: 2rem;
      max-width: 1400px;
      margin: 0 auto;
    }

    .loading-state, .error-state {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      min-height: 400px;
      gap: 1rem;
    }

    .spinner {
      width: 50px;
      height: 50px;
      border: 4px solid #f3f3f3;
      border-top: 4px solid #667eea;
      border-radius: 50%;
      animation: spin 1s linear infinite;
    }

    @keyframes spin {
      0% { transform: rotate(0deg); }
      100% { transform: rotate(360deg); }
    }

    .error-message {
      color: #dc2626;
      font-size: 1.1rem;
      margin: 0;
    }

    .btn-retry {
      padding: 0.75rem 1.5rem;
      background: #ef4444;
      color: white;
      border: none;
      border-radius: 8px;
      cursor: pointer;
      font-size: 1rem;
      font-weight: 500;
      transition: all 0.3s;
    }

    .btn-retry:hover {
      background: #dc2626;
    }

    .empty-state {
      text-align: center;
      padding: 2rem;
      color: #64748b;
      font-style: italic;
    }

    .empty-state.success {
      color: #10b981;
      font-weight: 500;
    }

    .last-update {
      color: #64748b;
      font-size: 0.9rem;
      margin: 0.5rem 0 0;
    }

    .sync-error {
      font-size: 0.8rem;
      color: #dc2626;
      margin-top: 0.25rem;
    }

    .dashboard-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 2rem;
    }

    .dashboard-header h1 {
      margin: 0 0 0.5rem;
      color: #1e293b;
      font-size: 2rem;
    }

    .subtitle {
      color: #64748b;
      margin: 0;
      font-size: 1.1rem;
    }

    .btn-refresh {
      padding: 0.75rem 1.5rem;
      background: #667eea;
      color: white;
      border: none;
      border-radius: 8px;
      cursor: pointer;
      font-size: 1rem;
      font-weight: 500;
      transition: all 0.3s;
    }

    .btn-refresh:hover:not(:disabled) {
      background: #5568d3;
      transform: translateY(-2px);
    }

    .btn-refresh:disabled {
      opacity: 0.6;
      cursor: not-allowed;
    }

    .stats-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(250px, 1fr));
      gap: 1.5rem;
      margin-bottom: 2rem;
    }

    .stat-card {
      background: white;
      border-radius: 12px;
      padding: 1.5rem;
      border-left: 4px solid;
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
      display: flex;
      gap: 1rem;
      transition: transform 0.3s;
    }

    .stat-card:hover {
      transform: translateY(-4px);
      box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
    }

    .stat-icon {
      width: 60px;
      height: 60px;
      border-radius: 12px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 2rem;
      flex-shrink: 0;
    }

    .stat-content {
      flex: 1;
    }

    .stat-content h3 {
      margin: 0 0 0.5rem;
      color: #64748b;
      font-size: 0.9rem;
      font-weight: 500;
    }

    .stat-value {
      font-size: 2rem;
      font-weight: 700;
      color: #1e293b;
      margin-bottom: 0.25rem;
    }

    .stat-trend {
      color: #10b981;
      font-size: 0.85rem;
      font-weight: 500;
    }

    .charts-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(400px, 1fr));
      gap: 1.5rem;
      margin-bottom: 2rem;
    }

    .chart-card {
      background: white;
      border-radius: 12px;
      padding: 1.5rem;
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
    }

    .chart-card h3 {
      margin: 0 0 1.5rem;
      color: #1e293b;
      font-size: 1.2rem;
    }

    .chart-placeholder {
      color: #64748b;
    }

    .city-row {
      display: flex;
      align-items: center;
      gap: 1rem;
      padding: 0.75rem 0;
      border-bottom: 1px solid #f1f5f9;
    }

    .city-row:last-child {
      border-bottom: none;
    }

    .city-name {
      width: 120px;
      font-weight: 500;
      color: #334155;
    }

    .city-bar {
      flex: 1;
      height: 24px;
      background: #f1f5f9;
      border-radius: 12px;
      overflow: hidden;
    }

    .bar-fill {
      height: 100%;
      background: linear-gradient(90deg, #667eea 0%, #764ba2 100%);
      border-radius: 12px;
      transition: width 0.3s;
    }

    .city-count {
      width: 120px;
      text-align: right;
      color: #64748b;
      font-size: 0.9rem;
    }

    .sync-list {
      max-height: 400px;
      overflow-y: auto;
    }

    .sync-item {
      display: flex;
      align-items: center;
      gap: 1rem;
      padding: 1rem;
      border-radius: 8px;
      margin-bottom: 0.5rem;
      background: #f8fafc;
    }

    .sync-item.success {
      background: #d1fae5;
    }

    .sync-item.error {
      background: #fee2e2;
    }

    .sync-icon {
      font-size: 1.5rem;
    }

    .sync-info {
      flex: 1;
    }

    .sync-city {
      font-weight: 600;
      color: #1e293b;
      margin-bottom: 0.25rem;
    }

    .sync-time {
      font-size: 0.85rem;
      color: #64748b;
    }

    .sync-status {
      font-weight: 500;
      font-size: 0.9rem;
    }

    .sync-item.success .sync-status {
      color: #065f46;
    }

    .sync-item.error .sync-status {
      color: #991b1b;
    }

    .actions-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(400px, 1fr));
      gap: 1.5rem;
    }

    .action-card {
      background: white;
      border-radius: 12px;
      padding: 1.5rem;
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
    }

    .action-card h3 {
      margin: 0 0 1.5rem;
      color: #1e293b;
      font-size: 1.2rem;
    }

    .action-buttons {
      display: grid;
      gap: 0.75rem;
    }

    .action-btn {
      display: flex;
      align-items: center;
      gap: 1rem;
      padding: 1rem;
      background: #f8fafc;
      border: 2px solid #e2e8f0;
      border-radius: 8px;
      cursor: pointer;
      transition: all 0.3s;
      font-size: 1rem;
      font-weight: 500;
      color: #334155;
    }

    .action-btn:hover {
      background: #667eea;
      border-color: #667eea;
      color: white;
      transform: translateX(4px);
    }

    .action-icon {
      font-size: 1.5rem;
    }

    .config-info {
      display: grid;
      gap: 1rem;
    }

    .config-item {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 0.75rem;
      background: #f8fafc;
      border-radius: 8px;
    }

    .config-label {
      font-weight: 500;
      color: #64748b;
    }

    .config-value {
      font-weight: 600;
      color: #1e293b;
      font-family: monospace;
      font-size: 0.95rem;
    }
  `
})
export class ForecastDashboardAdmin {
  private readonly adminApi = inject(AdminApiService);

  protected readonly statistics = signal<AdminStatistics | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly lastUpdate = signal<Date>(new Date());

  protected readonly stats = computed<StatCard[]>(() => {
    const stats = this.statistics();
    if (!stats) return [];

    const totaux = stats.totaux;
    const trends = stats.comparaison?.tendances;

    return [
      {
        title: 'Prévisions horaires',
        value: totaux.previsionsHoraires.toLocaleString(),
        icon: '📊',
        color: '#667eea',
        trend: trends?.previsionsHorairesEvolution 
          ? `${trends.previsionsHorairesEvolution > 0 ? '+' : ''}${trends.previsionsHorairesEvolution.toFixed(1)}% vs période précédente`
          : undefined
      },
      {
        title: 'Prévisions quotidiennes',
        value: totaux.previsionsQuotidiennes.toLocaleString(),
        icon: '📅',
        color: '#10b981',
        trend: trends?.previsionsQuotidiennesEvolution
          ? `${trends.previsionsQuotidiennesEvolution > 0 ? '+' : ''}${trends.previsionsQuotidiennesEvolution.toFixed(1)}% vs période précédente`
          : undefined
      },
      {
        title: 'Activités planifiées',
        value: totaux.activites.toLocaleString(),
        icon: '📋',
        color: '#f59e0b',
        trend: trends?.activitesEvolution
          ? `${trends.activitesEvolution > 0 ? '+' : ''}${trends.activitesEvolution.toFixed(1)}% vs période précédente`
          : undefined
      },
      {
        title: 'Taux de succès synchro',
        value: `${stats.synchronisation.tauxSucces.toFixed(1)}%`,
        icon: '✅',
        color: '#06b6d4',
        trend: `${stats.synchronisation.syncsReussies}/${stats.synchronisation.totalSyncs} réussies`
      }
    ];
  });

  protected readonly activitiesByType = computed(() => {
    const stats = this.statistics();
    return stats?.activitesParType || [];
  });

  protected readonly recentSyncs = computed(() => {
    const stats = this.statistics();
    return stats?.synchronisation.echecsRecents || [];
  });

  protected readonly recentEvents = computed(() => {
    const stats = this.statistics();
    return stats?.evenementsRecents || [];
  });

  constructor() {
    // Load initial data
    this.refresh();

    // Auto-refresh every 10 seconds
    interval(10000)
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.refresh());
  }

  protected refresh(): void {
    this.loading.set(true);
    this.error.set(null);

    this.adminApi.getStatistics('today').subscribe({
      next: (data) => {
        this.statistics.set(data);
        this.lastUpdate.set(new Date());
        this.loading.set(false);
      },
      error: (err) => {
        console.error('[Dashboard] Erreur lors du chargement des statistiques:', err);
        this.error.set('Impossible de charger les statistiques. Veuillez réessayer.');
        this.loading.set(false);
      }
    });
  }

  protected syncAll(): void {
    if (confirm('Voulez-vous synchroniser toutes les villes ?')) {
      this.adminApi.syncAll().subscribe({
        next: () => {
          alert('Synchronisation lancée pour toutes les villes configurées');
          setTimeout(() => this.refresh(), 2000);
        },
        error: (err) => {
          console.error('[Dashboard] Erreur lors de la synchronisation:', err);
          alert('Erreur lors du lancement de la synchronisation');
        }
      });
    }
  }

  protected cleanupOld(): void {
    alert('Fonctionnalité de nettoyage non implémentée');
  }

  protected exportData(): void {
    alert('Fonctionnalité d\'export non implémentée');
  }

  protected viewLogs(): void {
    alert('Visualisation des logs non implémentée');
  }

  protected formatDate(dateStr: string): string {
    const date = new Date(dateStr);
    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    const diffMins = Math.floor(diffMs / 60000);

    if (diffMins < 1) return 'À l\'instant';
    if (diffMins < 60) return `Il y a ${diffMins} min`;
    const diffHours = Math.floor(diffMins / 60);
    if (diffHours < 24) return `Il y a ${diffHours}h`;
    const diffDays = Math.floor(diffHours / 24);
    return `Il y a ${diffDays}j`;
  }
}
