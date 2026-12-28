import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { KeycloakService } from '../../core/auth/keycloak-service';
import { Router } from '@angular/router';

@Component({
  selector: 'app-login-page',
  standalone: true,
  imports: [CommonModule],
  styleUrl: './login-page.css',
  template: `
    <div class="auth-container">
      <!-- Left Side - Form Section -->
      <div class="auth-form-section">
        <div class="auth-card">
          <!-- Logo & Header -->
          <div class="auth-header">
            <div class="logo-circle">
              <span class="logo-icon">⛅</span>
            </div>
            <h1 class="auth-title">SkyCast</h1>
            <p class="auth-subtitle">Plateforme Météo Intelligente</p>
          </div>

          <!-- Tabs Navigation -->
          <div class="auth-tabs">
            <button 
              class="tab-btn" 
              [class.active]="activeTab() === 'login'"
              (click)="activeTab.set('login')"
              type="button">
              <span class="tab-icon">🔐</span>
              Connexion
            </button>
            <button 
              class="tab-btn" 
              [class.active]="activeTab() === 'register'"
              (click)="activeTab.set('register')"
              type="button">
              <span class="tab-icon">✨</span>
              Inscription
            </button>
          </div>

          <!-- Login Tab Content -->
          @if (activeTab() === 'login') {
            <div class="tab-content">
              <h2 class="form-title">Bon retour parmi nous !</h2>
              <p class="form-description">
                Connectez-vous pour accéder à vos prévisions météo personnalisées,
                gérer vos activités agricoles et suivre vos villes favorites.
              </p>

              <div class="features-grid">
                <div class="feature-item">
                  <span class="feature-icon">📊</span>
                  <span class="feature-text">Prévisions détaillées</span>
                </div>
                <div class="feature-item">
                  <span class="feature-icon">📋</span>
                  <span class="feature-text">Gestion d'activités</span>
                </div>
                <div class="feature-item">
                  <span class="feature-icon">⭐</span>
                  <span class="feature-text">Villes favorites</span>
                </div>
                <div class="feature-item">
                  <span class="feature-icon">🔔</span>
                  <span class="feature-text">Alertes personnalisées</span>
                </div>
              </div>

              <button type="button" class="btn-auth btn-primary" (click)="keycloak.login()">
                <span class="btn-icon">🔐</span>
                <span class="btn-text">Se connecter avec Keycloak</span>
                <span class="btn-arrow">→</span>
              </button>

              <div class="divider">
                <span class="divider-text">ou</span>
              </div>

              <button type="button" class="btn-auth btn-demo" (click)="continueAsGuest()">
                <span class="btn-icon">👤</span>
                <span class="btn-text">Continuer en mode visiteur</span>
              </button>
            </div>
          }

          <!-- Register Tab Content -->
          @if (activeTab() === 'register') {
            <div class="tab-content">
              <h2 class="form-title">Créez votre compte</h2>
              <p class="form-description">
                Rejoignez des milliers d'agriculteurs et météorologues qui font confiance
                à SkyCast pour optimiser leurs décisions basées sur la météo.
              </p>

              <div class="benefits-list">
                <div class="benefit-item">
                  <span class="benefit-icon">✅</span>
                  <div class="benefit-content">
                    <h3 class="benefit-title">Prévisions précises</h3>
                    <p class="benefit-text">Données météo en temps réel et prévisions jusqu'à 7 jours</p>
                  </div>
                </div>
                <div class="benefit-item">
                  <span class="benefit-icon">✅</span>
                  <div class="benefit-content">
                    <h3 class="benefit-title">Gestion intelligente</h3>
                    <p class="benefit-text">Planifiez vos activités avec des recommandations météo</p>
                  </div>
                </div>
                <div class="benefit-item">
                  <span class="benefit-icon">✅</span>
                  <div class="benefit-content">
                    <h3 class="benefit-title">Sécurisé & Privé</h3>
                    <p class="benefit-text">Vos données sont protégées avec les meilleurs standards</p>
                  </div>
                </div>
              </div>

              <button type="button" class="btn-auth btn-primary" (click)="keycloak.register()">
                <span class="btn-icon">✨</span>
                <span class="btn-text">Créer un compte gratuitement</span>
                <span class="btn-arrow">→</span>
              </button>

              <div class="terms-notice">
                <small>
                  En créant un compte, vous acceptez nos 
                  <a href="#" class="link">Conditions d'utilisation</a> et notre 
                  <a href="#" class="link">Politique de confidentialité</a>.
                </small>
              </div>
            </div>
          }

          <!-- Footer Info -->
          <div class="auth-footer">
            <div class="security-badge">
              <span class="badge-icon">🔒</span>
              <span class="badge-text">Authentification sécurisée par Keycloak</span>
            </div>
          </div>
        </div>

        <!-- Bottom Footer -->
        <div class="bottom-footer">
          <p>© 2026 SkyCast Platform · Tous droits réservés</p>
        </div>
      </div>

      <!-- Right Side - Hero Section -->
      <div class="auth-hero-section">
        <div class="hero-overlay"></div>
        
        <div class="hero-content">
          <div class="hero-badge">
            <span class="badge-pulse"></span>
            <span class="badge-label">⛅ Plateforme météo intelligente</span>
          </div>
          
          <h2 class="hero-title">
            La météo au service de
            <span class="hero-gradient">l'agriculture intelligente</span>
          </h2>
          
          <p class="hero-description">
            Optimisez vos décisions agricoles avec des prévisions météo ultra-précises,
            des analyses en temps réel et des recommandations personnalisées.
          </p>

          <div class="hero-stats">
            <div class="stat-item">
              <div class="stat-number">1,000+</div>
              <div class="stat-label">Utilisateurs actifs</div>
            </div>
            <div class="stat-divider"></div>
            <div class="stat-item">
              <div class="stat-number">50+</div>
              <div class="stat-label">Villes couvertes</div>
            </div>
            <div class="stat-divider"></div>
            <div class="stat-item">
              <div class="stat-number">99.9%</div>
              <div class="stat-label">Disponibilité</div>
            </div>
          </div>

          <div class="hero-features">
            <div class="hero-feature">
              <div class="feature-icon-box">📡</div>
              <div class="feature-info">
                <h3>Données en Temps Réel</h3>
                <p>Synchronisation automatique toutes les 6 heures</p>
              </div>
            </div>
            <div class="hero-feature">
              <div class="feature-icon-box">🎯</div>
              <div class="feature-info">
                <h3>Recommandations Intelligentes</h3>
                <p>IA pour optimiser vos activités agricoles</p>
              </div>
            </div>
            <div class="hero-feature">
              <div class="feature-icon-box">📱</div>
              <div class="feature-info">
                <h3>Multi-plateforme</h3>
                <p>Accessible sur desktop, mobile et tablette</p>
              </div>
            </div>
          </div>
        </div>

        <!-- Weather Animation -->
        <div class="weather-animation">
          <div class="animated-cloud cloud-1"></div>
          <div class="animated-cloud cloud-2"></div>
          <div class="animated-cloud cloud-3"></div>
          <div class="animated-sun"></div>
          <div class="stars">
            @for (star of [1,2,3,4,5,6,7,8]; track star) {
              <div class="star" [style.left.%]="star * 12" [style.top.%]="star * 10"></div>
            }
          </div>
        </div>
      </div>
    </div>
  `
})
export class LoginPage {
  protected readonly keycloak = inject(KeycloakService);
  protected readonly router = inject(Router);
  protected readonly activeTab = signal<'login' | 'register'>('login');

  protected continueAsGuest(): void {
    // User can browse without login - visitor mode
    this.router.navigate(['/']);
  }
}
