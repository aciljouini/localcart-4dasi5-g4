import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { Icon } from '../shared/ui/icon';
import { Sidebar } from './sidebar';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, Sidebar, Icon],
  host: { '(document:keydown.escape)': 'menuOpen.set(false)' },
  template: `
    <aside class="fixed inset-y-0 left-0 z-30 hidden transition-[width] lg:block" [class]="collapsed() ? 'w-20' : 'w-64'"><app-sidebar [collapsed]="collapsed()" /></aside>

    @if (menuOpen()) {
      <div class="fixed inset-0 z-40 lg:hidden">
        <button type="button" class="absolute inset-0 bg-slate-900/50" aria-label="Fermer le menu" (click)="menuOpen.set(false)"></button>
        <aside class="absolute inset-y-0 left-0 w-64"><app-sidebar (navigated)="menuOpen.set(false)" /></aside>
      </div>
    }

    <div class="flex min-h-screen flex-col transition-[padding]" [class]="collapsed() ? 'lg:pl-20' : 'lg:pl-64'">
      <header class="sticky top-0 z-20 flex h-16 items-center gap-3 border-b border-slate-200 bg-white px-4 sm:px-6">
        <button type="button" class="btn btn-ghost px-2 lg:hidden" aria-label="Ouvrir le menu" [attr.aria-expanded]="menuOpen()" (click)="menuOpen.set(true)">
          <app-icon name="menu" [size]="22" />
        </button>
        <button type="button" class="btn btn-ghost hidden px-2 lg:inline-flex" [attr.aria-label]="collapsed() ? 'Agrandir le menu' : 'Réduire le menu'" [attr.aria-expanded]="!collapsed()" (click)="collapsed.set(!collapsed())">
          <app-icon name="menu" [size]="22" />
        </button>
        <a routerLink="/" class="lg:hidden" aria-label="LocalCart, accueil"><img src="logo/logo-panier.svg" alt="" class="h-9 w-auto" /></a>
        <div class="ml-auto flex min-w-0 items-center gap-3">
          @if (auth.isLoggedIn()) {
            <a [routerLink]="['/users', auth.userId()]" class="hidden min-w-0 items-center gap-2 text-sm font-medium text-slate-900 hover:underline sm:flex">
              <span class="grid size-8 shrink-0 place-items-center rounded-full bg-primary-100 text-primary-700"><app-icon name="user" [size]="16" /></span>
              <span class="truncate">{{ auth.username() }}</span>
            </a>
            @for (role of auth.roles(); track role) {
              <span class="badge bg-primary-50 text-primary-700">{{ role }}</span>
            } @empty {
              <span class="badge bg-amber-100 text-amber-900">Aucun rôle</span>
            }
            <button type="button" class="btn btn-secondary btn-sm" (click)="auth.logout()">
              <app-icon name="logout" [size]="16" /> <span class="hidden sm:inline">Se déconnecter</span><span class="sr-only sm:hidden">Se déconnecter</span>
            </button>
          } @else {
            <button type="button" class="btn btn-primary btn-sm" (click)="auth.login()">
              <app-icon name="login" [size]="16" /> Se connecter
            </button>
          }
        </div>
      </header>

      @if (auth.unavailable()) {
        <p class="bg-amber-100 px-6 py-2 text-sm text-amber-900" role="status">
          Le serveur d'authentification ne répond pas : seul le catalogue public est accessible.
        </p>
      }

      <main class="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:py-8"><router-outlet /></main>

      <footer class="border-t border-slate-200 px-6 py-4 text-center text-xs text-slate-500">
        LocalCart, projet universitaire Esprit
      </footer>
    </div>
  `,
})
export class Shell {
  protected readonly auth = inject(AuthService);
  /** Menu mobile ouvert par-dessus la page. */
  protected readonly menuOpen = signal(false);
  /** Barre latérale réduite aux icônes sur grand écran. */
  protected readonly collapsed = signal(false);
}
