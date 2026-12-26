import { Component, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ForecastApi } from '../forecasts/data/forecast-api';
import { CatalogStore } from '../locations/data/city-catalog';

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
      <div class="dashboard-header">
        <div>
          <h1>📊 Dashboard Prévisions (MS3)</h1>
          <p class="subtitle">Vue d'ensemble de votre microservice</p>
        </div>
        <button class="btn-refresh" (click)="refresh()">
          🔄 Actualiser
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
          <h3>🌡️ Prévisions par ville</h3>
          <div class="chart-placeholder">
            <p>Statistiques des prévisions disponibles</p>
            @for (city of citiesWithData(); track city.id) {
              <div class="city-row">
                <span class="city-name">{{ city.name }}</span>
                <div class="city-bar">
                  <div class="bar-fill" [style.width.%]="city.percentage"></div>
                </div>
                <span class="city-count">{{ city.count }} prévisions</span>
              </div>
            }
          </div>
        </div>

        <div class="chart-card">
          <h3>⚡ Synchronisations récentes</h3>
          <div class="sync-list">
            @for (sync of recentSyncs(); track $index) {
              <div class="sync-item" [class.success]="sync.success" [class.error]="!sync.success">
                <div class="sync-icon">
                  {{ sync.success ? '✅' : '❌' }}
                </div>
                <div class="sync-info">
                  <div class="sync-city">{{ sync.city }}</div>
                  <div class="sync-time">{{ sync.time }}</div>
                </div>
                <div class="sync-status">
                  {{ sync.success ? 'Succès' : 'Échec' }}
                </div>
              </div>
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
            <button class="action-btn" (click)="cleanupOld()">
              <span class="action-icon">🧹</span>
              <span>Nettoyer anciennes prévisions</span>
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
              <span class="config-label">Version API:</span>
              <span class="config-value">v1.0.0</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: `
    .admin-dashboard {
      padding: 2rem;
      max-width: 1400px;
      margin: 0 auto;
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

    .btn-refresh:hover {
      background: #5568d3;
      transform: translateY(-2px);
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
  private readonly api = inject(ForecastApi);
  private readonly catalog = inject(CatalogStore);

  protected readonly stats = computed<StatCard[]>(() => [
    {
      title: 'Prévisions totales',
      value: '1,234',
      icon: '📊',
      color: '#667eea',
      trend: '+12% ce mois'
    },
    {
      title: 'Villes synchronisées',
      value: this.catalog.publicCities().length,
      icon: '🌍',
      color: '#10b981'
    },
    {
      title: 'Synchros aujourd\'hui',
      value: '24',
      icon: '🔄',
      color: '#f59e0b',
      trend: 'Toutes réussies'
    },
    {
      title: 'Taux de succès',
      value: '98.5%',
      icon: '✅',
      color: '#06b6d4',
      trend: '+2.3% vs hier'
    }
  ]);

  protected readonly citiesWithData = computed(() => {
    const cities = this.catalog.publicCities();
    const max = Math.max(...cities.map(() => Math.random() * 100 + 50));
    
    return cities.slice(0, 5).map(city => ({
      id: city.id,
      name: city.name,
      count: Math.floor(Math.random() * 100 + 50),
      percentage: Math.random() * 80 + 20
    }));
  });

  protected readonly recentSyncs = signal([
    { city: 'Tunis', time: 'Il y a 5 min', success: true },
    { city: 'Sfax', time: 'Il y a 12 min', success: true },
    { city: 'Sousse', time: 'Il y a 18 min', success: false },
    { city: 'Monastir', time: 'Il y a 25 min', success: true },
    { city: 'La Marsa', time: 'Il y a 32 min', success: true },
  ]);

  protected refresh(): void {
    console.log('Refreshing dashboard...');
    // TODO: Implement actual refresh logic
  }

  protected syncAll(): void {
    console.log('Syncing all cities...');
    // TODO: Implement sync all
  }

  protected cleanupOld(): void {
    console.log('Cleaning up old forecasts...');
    // TODO: Implement cleanup
  }

  protected exportData(): void {
    console.log('Exporting data...');
    // TODO: Implement export
  }

  protected viewLogs(): void {
    console.log('Viewing logs...');
    // TODO: Implement logs viewer
  }
}
