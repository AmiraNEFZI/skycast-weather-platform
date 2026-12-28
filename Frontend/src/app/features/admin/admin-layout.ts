import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { CommonModule } from '@angular/common';
import { KeycloakService } from '../../core/auth/keycloak-service';
import { SESSION } from '../../core/session/session-provider';

@Component({
  selector: 'app-admin-layout',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterOutlet],
  template: `
    <div class="admin-layout">
      <!-- Sidebar Admin -->
      <aside class="admin-sidebar">
        <div class="admin-brand">
          <div class="brand-icon">👨‍💼</div>
          <div class="brand-info">
            <h2>Admin Panel</h2>
            <p>SkyCast Platform</p>
          </div>
        </div>

        <nav class="admin-nav">
          <div class="nav-section">
            <h3>🏠 Général</h3>
            <a routerLink="/administration/dashboard" routerLinkActive="active" class="nav-item">
              📊 Dashboard MS3
            </a>
            <a routerLink="/administration/catalogue" routerLinkActive="active" class="nav-item">
              🏛️ Catalogue Villes
            </a>
          </div>

          <div class="nav-section">
            <h3>☀️ Météo & Prévisions</h3>
            <a routerLink="/administration/meteo" routerLinkActive="active" class="nav-item">
              🌡️ Météo Actuelle
            </a>
            <a routerLink="/administration/previsions" routerLinkActive="active" class="nav-item">
              📈 Prévisions (MS3)
            </a>
            <a routerLink="/administration/air-et-uv" routerLinkActive="active" class="nav-item">
              🌫️ Air et UV
            </a>
          </div>

          <div class="nav-section">
            <h3>💧 Services</h3>
            <a routerLink="/administration/irrigation" routerLinkActive="active" class="nav-item">
              💧 Irrigation
            </a>
            <a routerLink="/administration/activites" routerLinkActive="active" class="nav-item">
              📋 Activités Utilisateurs
            </a>
          </div>

          <div class="nav-section">
            <h3>👥 Utilisateurs</h3>
            <a routerLink="/administration/comptes" routerLinkActive="active" class="nav-item">
              👤 Gestion Comptes
            </a>
          </div>
        </nav>

        <div class="admin-footer">
          <button class="btn-logout" (click)="logout()">
            🚪 Déconnexion
          </button>
        </div>
      </aside>

      <!-- Main Content -->
      <div class="admin-main">
        <!-- Top Bar -->
        <header class="admin-header">
          <div class="header-left">
            <button class="btn-menu" (click)="toggleSidebar()">☰</button>
            <div class="breadcrumb">
              <span class="breadcrumb-item">Administration</span>
              <span class="breadcrumb-separator">/</span>
              <span class="breadcrumb-current">{{ getCurrentPage() }}</span>
            </div>
          </div>
          
          <div class="header-right">
            <div class="admin-user">
              <div class="user-avatar">👨‍💼</div>
              <div class="user-info">
                <div class="user-name">{{ getAdminName() }}</div>
                <div class="user-role">Administrateur</div>
              </div>
            </div>
          </div>
        </header>

        <!-- Content Area -->
        <main class="admin-content">
          <router-outlet></router-outlet>
        </main>
      </div>
    </div>
  `,
  styles: `
    .admin-layout {
      display: flex;
      min-height: 100vh;
      background: #f8fafc;
    }

    /* Sidebar */
    .admin-sidebar {
      width: 280px;
      background: linear-gradient(180deg, #1e293b 0%, #0f172a 100%);
      color: white;
      display: flex;
      flex-direction: column;
      position: fixed;
      height: 100vh;
      left: 0;
      top: 0;
      z-index: 1000;
      box-shadow: 4px 0 24px rgba(0, 0, 0, 0.12);
    }

    .admin-brand {
      padding: 2rem 1.5rem;
      border-bottom: 1px solid rgba(255, 255, 255, 0.1);
      display: flex;
      align-items: center;
      gap: 1rem;
    }

    .brand-icon {
      width: 48px;
      height: 48px;
      background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
      border-radius: 12px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 1.5rem;
    }

    .brand-info h2 {
      margin: 0;
      font-size: 1.25rem;
      font-weight: 600;
    }

    .brand-info p {
      margin: 0;
      font-size: 0.85rem;
      color: #94a3b8;
    }

    /* Navigation */
    .admin-nav {
      flex: 1;
      overflow-y: auto;
      padding: 1.5rem 0;
    }

    .nav-section {
      margin-bottom: 2rem;
    }

    .nav-section h3 {
      padding: 0 1.5rem;
      margin: 0 0 0.75rem;
      font-size: 0.75rem;
      text-transform: uppercase;
      letter-spacing: 0.5px;
      color: #64748b;
      font-weight: 600;
    }

    .nav-item {
      display: flex;
      align-items: center;
      padding: 0.75rem 1.5rem;
      color: #cbd5e1;
      text-decoration: none;
      transition: all 0.3s;
      font-size: 0.95rem;
      border-left: 3px solid transparent;
    }

    .nav-item:hover {
      background: rgba(255, 255, 255, 0.05);
      color: white;
      border-left-color: #667eea;
    }

    .nav-item.active {
      background: rgba(102, 126, 234, 0.15);
      color: white;
      border-left-color: #667eea;
      font-weight: 500;
    }

    /* Footer */
    .admin-footer {
      padding: 1.5rem;
      border-top: 1px solid rgba(255, 255, 255, 0.1);
    }

    .btn-logout {
      width: 100%;
      padding: 0.75rem;
      background: rgba(239, 68, 68, 0.1);
      color: #fca5a5;
      border: 1px solid rgba(239, 68, 68, 0.3);
      border-radius: 8px;
      cursor: pointer;
      font-size: 0.95rem;
      font-weight: 500;
      transition: all 0.3s;
    }

    .btn-logout:hover {
      background: #ef4444;
      color: white;
      border-color: #ef4444;
    }

    /* Main Content */
    .admin-main {
      flex: 1;
      margin-left: 280px;
      display: flex;
      flex-direction: column;
    }

    /* Header */
    .admin-header {
      background: white;
      padding: 1rem 2rem;
      border-bottom: 1px solid #e2e8f0;
      display: flex;
      justify-content: space-between;
      align-items: center;
      position: sticky;
      top: 0;
      z-index: 100;
      box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);
    }

    .header-left {
      display: flex;
      align-items: center;
      gap: 1.5rem;
    }

    .btn-menu {
      display: none;
      padding: 0.5rem;
      background: #f1f5f9;
      border: none;
      border-radius: 6px;
      cursor: pointer;
      font-size: 1.25rem;
    }

    .breadcrumb {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      color: #64748b;
      font-size: 0.95rem;
    }

    .breadcrumb-current {
      color: #1e293b;
      font-weight: 600;
    }

    .breadcrumb-separator {
      color: #cbd5e1;
    }

    .header-right {
      display: flex;
      align-items: center;
      gap: 1rem;
    }

    .admin-user {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.5rem 1rem;
      background: #f8fafc;
      border-radius: 8px;
    }

    .user-avatar {
      width: 40px;
      height: 40px;
      background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
      border-radius: 50%;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 1.25rem;
    }

    .user-info {
      display: flex;
      flex-direction: column;
    }

    .user-name {
      font-weight: 600;
      color: #1e293b;
      font-size: 0.9rem;
    }

    .user-role {
      font-size: 0.8rem;
      color: #64748b;
    }

    /* Content */
    .admin-content {
      flex: 1;
      padding: 0;
      overflow-y: auto;
    }

    /* Responsive */
    @media (max-width: 1024px) {
      .admin-sidebar {
        transform: translateX(-100%);
        transition: transform 0.3s;
      }

      .admin-sidebar.open {
        transform: translateX(0);
      }

      .admin-main {
        margin-left: 0;
      }

      .btn-menu {
        display: block;
      }
    }
  `
})
export class AdminLayout {
  private router = inject(Router);
  private keycloak = inject(KeycloakService);
  private session = inject(SESSION).current;

  protected getCurrentPage(): string {
    const url = this.router.url;
    if (url.includes('dashboard')) return 'Dashboard MS3';
    if (url.includes('catalogue')) return 'Catalogue';
    if (url.includes('previsions')) return 'Prévisions';
    if (url.includes('meteo')) return 'Météo';
    if (url.includes('air-et-uv')) return 'Air et UV';
    if (url.includes('irrigation')) return 'Irrigation';
    if (url.includes('activites')) return 'Activités';
    if (url.includes('comptes')) return 'Comptes';
    return 'Administration';
  }

  protected toggleSidebar(): void {
    const sidebar = document.querySelector('.admin-sidebar');
    sidebar?.classList.toggle('open');
  }

  protected logout(): void {
    this.keycloak.logout();
  }

  protected getAdminName(): string {
    const currentSession = this.session();
    return currentSession.role !== 'visitor' ? currentSession.name : 'Admin SkyCast';
  }
}
