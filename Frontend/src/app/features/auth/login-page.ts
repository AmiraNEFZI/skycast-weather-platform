import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-login-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="login-container">
      <div class="login-card">
        <div class="login-header">
          <h1>☀️ SkyCast</h1>
          <p class="subtitle">Votre plateforme météo intelligente</p>
        </div>

        <div class="tab-nav">
          <button 
            type="button"
            [class.active]="activeTab() === 'login'"
            (click)="activeTab.set('login')">
            Connexion
          </button>
          <button 
            type="button"
            [class.active]="activeTab() === 'signup'"
            (click)="activeTab.set('signup')">
            Inscription
          </button>
        </div>

        @if (activeTab() === 'login') {
          <form class="login-form" (ngSubmit)="handleLogin()">
            <h2>Bienvenue</h2>
            
            @if (error()) {
              <div class="error-message" role="alert">
                {{ error() }}
              </div>
            }

            <div class="form-group">
              <label for="login-email">Email</label>
              <input
                id="login-email"
                type="email"
                [(ngModel)]="loginEmail"
                name="email"
                placeholder="votre@email.tn"
                required
                autocomplete="username"
              />
            </div>

            <div class="form-group">
              <label for="login-password">Mot de passe</label>
              <input
                id="login-password"
                type="password"
                [(ngModel)]="loginPassword"
                name="password"
                placeholder="••••••••"
                required
                autocomplete="current-password"
              />
            </div>

            <div class="form-options">
              <label class="checkbox-label">
                <input type="checkbox" [(ngModel)]="rememberMe" name="remember" />
                Se souvenir de moi
              </label>
              <a href="#" class="forgot-link">Mot de passe oublié?</a>
            </div>

            <button type="submit" class="btn-primary" [disabled]="loading()">
              @if (loading()) {
                <span class="spinner"></span>
                Connexion en cours...
              } @else {
                Se connecter
              }
            </button>

            <div class="divider">
              <span>ou</span>
            </div>

            <div class="test-accounts">
              <p class="test-title">🧪 Comptes de test:</p>
              <button type="button" class="btn-secondary" (click)="quickLogin('admin')">
                👨‍💼 Admin (admin@skycast.tn)
              </button>
              <button type="button" class="btn-secondary" (click)="quickLogin('user')">
                👤 Utilisateur (user@skycast.tn)
              </button>
            </div>
          </form>
        }

        @if (activeTab() === 'signup') {
          <form class="login-form" (ngSubmit)="handleSignup()">
            <h2>Créer un compte</h2>
            
            @if (error()) {
              <div class="error-message" role="alert">
                {{ error() }}
              </div>
            }

            @if (success()) {
              <div class="success-message" role="status">
                {{ success() }}
              </div>
            }

            <div class="form-row">
              <div class="form-group">
                <label for="signup-firstname">Prénom</label>
                <input
                  id="signup-firstname"
                  type="text"
                  [(ngModel)]="signupFirstName"
                  name="firstname"
                  placeholder="Jean"
                  required
                />
              </div>
              <div class="form-group">
                <label for="signup-lastname">Nom</label>
                <input
                  id="signup-lastname"
                  type="text"
                  [(ngModel)]="signupLastName"
                  name="lastname"
                  placeholder="Dupont"
                  required
                />
              </div>
            </div>

            <div class="form-group">
              <label for="signup-email">Email</label>
              <input
                id="signup-email"
                type="email"
                [(ngModel)]="signupEmail"
                name="email"
                placeholder="jean.dupont@email.tn"
                required
                autocomplete="username"
              />
            </div>

            <div class="form-group">
              <label for="signup-password">Mot de passe</label>
              <input
                id="signup-password"
                type="password"
                [(ngModel)]="signupPassword"
                name="password"
                placeholder="••••••••"
                required
                autocomplete="new-password"
                minlength="8"
              />
              <small class="hint">Minimum 8 caractères</small>
            </div>

            <div class="form-group">
              <label for="signup-confirm">Confirmer le mot de passe</label>
              <input
                id="signup-confirm"
                type="password"
                [(ngModel)]="signupConfirm"
                name="confirm"
                placeholder="••••••••"
                required
                autocomplete="new-password"
              />
            </div>

            <label class="checkbox-label">
              <input type="checkbox" [(ngModel)]="acceptTerms" name="terms" required />
              J'accepte les <a href="#">conditions d'utilisation</a>
            </label>

            <button type="submit" class="btn-primary" [disabled]="loading() || !acceptTerms">
              @if (loading()) {
                <span class="spinner"></span>
                Création en cours...
              } @else {
                Créer mon compte
              }
            </button>
          </form>
        }

        <div class="login-footer">
          <p>© 2026 SkyCast Platform · Tous droits réservés</p>
        </div>
      </div>

      <div class="login-bg">
        <div class="weather-animation">
          <div class="cloud cloud-1"></div>
          <div class="cloud cloud-2"></div>
          <div class="cloud cloud-3"></div>
          <div class="sun"></div>
        </div>
      </div>
    </div>
  `,
  styles: `
    .login-container {
      min-height: 100vh;
      display: grid;
      grid-template-columns: 1fr 1fr;
      background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
    }

    .login-card {
      display: flex;
      flex-direction: column;
      justify-content: center;
      align-items: center;
      padding: 3rem;
      background: white;
    }

    .login-header {
      text-align: center;
      margin-bottom: 2rem;
    }

    .login-header h1 {
      font-size: 2.5rem;
      margin: 0 0 0.5rem;
      color: #667eea;
      font-weight: 700;
    }

    .subtitle {
      color: #64748b;
      margin: 0;
      font-size: 1.1rem;
    }

    .tab-nav {
      display: flex;
      gap: 0;
      margin-bottom: 2rem;
      border-radius: 12px;
      overflow: hidden;
      border: 2px solid #e2e8f0;
    }

    .tab-nav button {
      padding: 0.75rem 2rem;
      border: none;
      background: white;
      color: #64748b;
      cursor: pointer;
      font-size: 1rem;
      font-weight: 500;
      transition: all 0.3s;
    }

    .tab-nav button.active {
      background: #667eea;
      color: white;
    }

    .login-form {
      width: 100%;
      max-width: 400px;
    }

    .login-form h2 {
      margin: 0 0 1.5rem;
      color: #1e293b;
      font-size: 1.5rem;
    }

    .form-group {
      margin-bottom: 1.25rem;
      flex: 1;
    }

    .form-row {
      display: flex;
      gap: 1rem;
    }

    .form-group label {
      display: block;
      margin-bottom: 0.5rem;
      color: #334155;
      font-weight: 500;
      font-size: 0.95rem;
    }

    .form-group input {
      width: 100%;
      padding: 0.75rem 1rem;
      border: 2px solid #e2e8f0;
      border-radius: 8px;
      font-size: 1rem;
      transition: all 0.3s;
      box-sizing: border-box;
    }

    .form-group input:focus {
      outline: none;
      border-color: #667eea;
      box-shadow: 0 0 0 3px rgba(102, 126, 234, 0.1);
    }

    .hint {
      display: block;
      margin-top: 0.25rem;
      color: #64748b;
      font-size: 0.85rem;
    }

    .form-options {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.5rem;
      font-size: 0.9rem;
    }

    .checkbox-label {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      color: #334155;
      cursor: pointer;
      margin-bottom: 1rem;
    }

    .checkbox-label input[type="checkbox"] {
      width: auto;
    }

    .forgot-link {
      color: #667eea;
      text-decoration: none;
      font-weight: 500;
    }

    .forgot-link:hover {
      text-decoration: underline;
    }

    .btn-primary, .btn-secondary {
      width: 100%;
      padding: 1rem;
      border: none;
      border-radius: 8px;
      font-size: 1rem;
      font-weight: 600;
      cursor: pointer;
      transition: all 0.3s;
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 0.5rem;
    }

    .btn-primary {
      background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
      color: white;
      margin-bottom: 1rem;
    }

    .btn-primary:hover:not(:disabled) {
      transform: translateY(-2px);
      box-shadow: 0 10px 25px rgba(102, 126, 234, 0.3);
    }

    .btn-primary:disabled {
      opacity: 0.6;
      cursor: not-allowed;
    }

    .btn-secondary {
      background: #f1f5f9;
      color: #334155;
      padding: 0.75rem;
      font-size: 0.9rem;
      margin-bottom: 0.5rem;
    }

    .btn-secondary:hover {
      background: #e2e8f0;
    }

    .divider {
      text-align: center;
      margin: 1.5rem 0;
      position: relative;
    }

    .divider::before,
    .divider::after {
      content: '';
      position: absolute;
      top: 50%;
      width: 45%;
      height: 1px;
      background: #e2e8f0;
    }

    .divider::before { left: 0; }
    .divider::after { right: 0; }

    .divider span {
      background: white;
      padding: 0 1rem;
      color: #64748b;
      font-size: 0.9rem;
    }

    .test-accounts {
      margin-top: 1rem;
    }

    .test-title {
      text-align: center;
      color: #64748b;
      margin-bottom: 0.75rem;
      font-size: 0.9rem;
    }

    .error-message {
      padding: 1rem;
      background: #fee2e2;
      border: 1px solid #fca5a5;
      border-radius: 8px;
      color: #991b1b;
      margin-bottom: 1rem;
      font-size: 0.95rem;
    }

    .success-message {
      padding: 1rem;
      background: #d1fae5;
      border: 1px solid #6ee7b7;
      border-radius: 8px;
      color: #065f46;
      margin-bottom: 1rem;
      font-size: 0.95rem;
    }

    .spinner {
      width: 16px;
      height: 16px;
      border: 2px solid rgba(255, 255, 255, 0.3);
      border-top-color: white;
      border-radius: 50%;
      animation: spin 0.6s linear infinite;
    }

    @keyframes spin {
      to { transform: rotate(360deg); }
    }

    .login-footer {
      margin-top: 2rem;
      text-align: center;
      color: #94a3b8;
      font-size: 0.85rem;
    }

    .login-bg {
      position: relative;
      overflow: hidden;
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .weather-animation {
      position: relative;
      width: 100%;
      height: 100%;
    }

    .sun {
      position: absolute;
      width: 150px;
      height: 150px;
      background: #fbbf24;
      border-radius: 50%;
      top: 20%;
      right: 20%;
      box-shadow: 0 0 60px rgba(251, 191, 36, 0.6);
      animation: pulse 3s ease-in-out infinite;
    }

    .cloud {
      position: absolute;
      background: rgba(255, 255, 255, 0.9);
      border-radius: 100px;
    }

    .cloud::before,
    .cloud::after {
      content: '';
      position: absolute;
      background: rgba(255, 255, 255, 0.9);
      border-radius: 100px;
    }

    .cloud-1 {
      width: 100px;
      height: 40px;
      top: 30%;
      left: 10%;
      animation: float 20s ease-in-out infinite;
    }

    .cloud-1::before {
      width: 50px;
      height: 50px;
      top: -25px;
      left: 10px;
    }

    .cloud-1::after {
      width: 60px;
      height: 40px;
      top: -20px;
      right: 10px;
    }

    .cloud-2 {
      width: 120px;
      height: 50px;
      top: 50%;
      left: 60%;
      animation: float 25s ease-in-out infinite;
      animation-delay: -5s;
    }

    .cloud-2::before {
      width: 60px;
      height: 60px;
      top: -30px;
      left: 15px;
    }

    .cloud-2::after {
      width: 70px;
      height: 50px;
      top: -25px;
      right: 15px;
    }

    .cloud-3 {
      width: 90px;
      height: 35px;
      top: 70%;
      left: 20%;
      animation: float 18s ease-in-out infinite;
      animation-delay: -10s;
    }

    .cloud-3::before {
      width: 45px;
      height: 45px;
      top: -20px;
      left: 10px;
    }

    .cloud-3::after {
      width: 50px;
      height: 35px;
      top: -18px;
      right: 10px;
    }

    @keyframes float {
      0%, 100% {
        transform: translateX(0) translateY(0);
      }
      50% {
        transform: translateX(50px) translateY(-20px);
      }
    }

    @keyframes pulse {
      0%, 100% {
        transform: scale(1);
      }
      50% {
        transform: scale(1.05);
      }
    }

    @media (max-width: 1024px) {
      .login-container {
        grid-template-columns: 1fr;
      }

      .login-bg {
        display: none;
      }

      .login-card {
        min-height: 100vh;
      }
    }
  `
})
export class LoginPage {
  private router = inject(Router);
  
  protected activeTab = signal<'login' | 'signup'>('login');
  protected loading = signal(false);
  protected error = signal('');
  protected success = signal('');
  
  // Login form
  protected loginEmail = '';
  protected loginPassword = '';
  protected rememberMe = false;
  
  // Signup form
  protected signupFirstName = '';
  protected signupLastName = '';
  protected signupEmail = '';
  protected signupPassword = '';
  protected signupConfirm = '';
  protected acceptTerms = false;

  protected async handleLogin(): Promise<void> {
    this.error.set('');
    this.loading.set(true);

    try {
      // TODO: Implement Keycloak login
      await new Promise(resolve => setTimeout(resolve, 1500));
      
      // For now, mock login
      if (this.loginEmail && this.loginPassword) {
        this.router.navigate(['/']);
      } else {
        this.error.set('Email ou mot de passe invalide');
      }
    } catch (err) {
      this.error.set('Erreur lors de la connexion. Veuillez réessayer.');
    } finally {
      this.loading.set(false);
    }
  }

  protected async quickLogin(type: 'admin' | 'user'): Promise<void> {
    if (type === 'admin') {
      this.loginEmail = 'admin@skycast.tn';
      this.loginPassword = 'admin123';
    } else {
      this.loginEmail = 'user@skycast.tn';
      this.loginPassword = 'user123';
    }
    await this.handleLogin();
  }

  protected async handleSignup(): Promise<void> {
    this.error.set('');
    this.success.set('');
    this.loading.set(true);

    try {
      // Validation
      if (this.signupPassword !== this.signupConfirm) {
        this.error.set('Les mots de passe ne correspondent pas');
        this.loading.set(false);
        return;
      }

      if (this.signupPassword.length < 8) {
        this.error.set('Le mot de passe doit contenir au moins 8 caractères');
        this.loading.set(false);
        return;
      }

      // TODO: Implement Keycloak registration
      await new Promise(resolve => setTimeout(resolve, 2000));
      
      this.success.set('Compte créé avec succès! Vous pouvez maintenant vous connecter.');
      
      // Reset form
      this.signupFirstName = '';
      this.signupLastName = '';
      this.signupEmail = '';
      this.signupPassword = '';
      this.signupConfirm = '';
      this.acceptTerms = false;
      
      // Switch to login tab after 2 seconds
      setTimeout(() => {
        this.activeTab.set('login');
        this.success.set('');
      }, 2000);
      
    } catch (err) {
      this.error.set('Erreur lors de la création du compte. Veuillez réessayer.');
    } finally {
      this.loading.set(false);
    }
  }
}
