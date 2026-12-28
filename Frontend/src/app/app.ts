import { Component, inject } from '@angular/core';
import { NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map, startWith } from 'rxjs';
import { DemoStorage } from './core/demo/demo-storage';
import { AppShell } from './layout/app-shell';

@Component({
  imports: [AppShell, RouterOutlet],
  selector: 'app-root',
  template: `
    @if (resetting()) {
      <main><p role="status">Réinitialisation de la démonstration…</p></main>
    } @else {
      @if (isAdminRoute()) {
        <!-- Admin backoffice: NO AppShell, direct router-outlet -->
        <router-outlet />
      } @else {
        <!-- Normal frontoffice: WITH AppShell -->
        <app-shell><router-outlet /></app-shell>
      }
    }
  `,
})
export class App {
  private readonly router = inject(Router);
  protected readonly resetting = inject(DemoStorage).resetting;
  
  // Track if current route is admin
  protected readonly isAdminRoute = toSignal(
    this.router.events.pipe(
      filter(event => event instanceof NavigationEnd),
      map(() => {
        const isAdmin = this.router.url.startsWith('/administration');
        console.log('[App] Route changed:', this.router.url, '-> isAdmin:', isAdmin);
        return isAdmin;
      }),
      startWith(this.router.url.startsWith('/administration'))
    ),
    { initialValue: this.router.url.startsWith('/administration') }
  );
  
  constructor() {
    console.log('[App] Initialized, initial URL:', this.router.url);
    console.log('[App] Initial isAdminRoute:', this.isAdminRoute());
  }
}
