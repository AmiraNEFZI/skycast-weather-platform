import { inject, Injectable } from '@angular/core';
import { Router } from '@angular/router';
import { SESSION } from '../session/session-provider';

/**
 * Service that redirects admin users to /administration/dashboard after login.
 * Regular users stay on the current page.
 */
@Injectable({ providedIn: 'root' })
export class PostLoginRedirect {
  private readonly router = inject(Router);
  private readonly session = inject(SESSION);

  constructor() {
    console.log('[PostLoginRedirect] Service initialized');
    
    // Listen for session changes (login events)
    this.session.changes.subscribe(() => {
      const currentSession = this.session.current();
      console.log('[PostLoginRedirect] Session changed, role:', currentSession.role);
      
      // Delay to allow routing to settle
      setTimeout(() => this.handlePostLogin(), 200);
    });
    
    // Check on init after everything loads
    setTimeout(() => {
      console.log('[PostLoginRedirect] Initial check after app load');
      this.handlePostLogin();
    }, 1000);
  }

  private handlePostLogin(): void {
    const currentSession = this.session.current();
    const currentUrl = this.router.url;
    
    console.log('[PostLoginRedirect] Checking:', {
      role: currentSession.role,
      url: currentUrl,
      name: 'name' in currentSession ? currentSession.name : undefined
    });
    
    // Only proceed if user is logged in (not visitor)
    if (currentSession.role === 'visitor') {
      console.log('[PostLoginRedirect] Still visitor, skipping');
      return;
    }
    
    // Skip redirect if already on login/registration/access pages (avoid loops)
    if (currentUrl.startsWith('/login') || currentUrl.startsWith('/connexion') || currentUrl.startsWith('/acces-refuse')) {
      console.log('[PostLoginRedirect] On auth page, applying post-login redirect');
    } else if (!this.isFirstLogin) {
      // Not first login and not on auth page - keep current page (reload scenario)
      console.log('[PostLoginRedirect] Reload detected, keeping current page:', currentUrl);
      return;
    }
    
    this.isFirstLogin = false;
    
    // Admin should always go to backoffice
    if (currentSession.role === 'admin') {
      // If admin is NOT already on backoffice, redirect
      if (!currentUrl.startsWith('/administration')) {
        console.log('[PostLoginRedirect] ✅ Admin detected, redirecting to backoffice dashboard');
        this.router.navigate(['/administration/dashboard'], { replaceUrl: true });
      } else {
        console.log('[PostLoginRedirect] Admin already on backoffice path:', currentUrl);
      }
    } else {
      // Regular user stays on frontoffice home page
      console.log('[PostLoginRedirect] Non-admin user, redirecting to home');
      if (currentUrl.startsWith('/login') || currentUrl.startsWith('/connexion') || 
          currentUrl.startsWith('/acces-refuse') || currentUrl === '/') {
        this.router.navigate(['/'], { replaceUrl: true });
      }
    }
  }
  
  private isFirstLogin = true;
}
