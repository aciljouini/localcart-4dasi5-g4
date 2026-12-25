import { Injectable, computed, signal } from '@angular/core';
import Keycloak, { KeycloakTokenParsed } from 'keycloak-js';
import { environment } from '../../../environments/environment';

export type Role = 'BUYER' | 'SELLER' | 'ADMIN';
export const ROLES: readonly Role[] = ['BUYER', 'SELLER', 'ADMIN'];

/** Façade unique autour de keycloak-js : aucun autre fichier ne manipule le token. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak(environment.keycloak);
  private readonly claims = signal<KeycloakTokenParsed | null>(null);

  /** true si Keycloak n'a pas répondu au démarrage : le catalogue public reste consultable. */
  readonly unavailable = signal(false);

  readonly isLoggedIn = computed(() => this.claims() !== null);
  /** Identifiant Keycloak (claim sub), utilisé comme customerId / sellerId / authorId par le backend. */
  readonly userId = computed(() => this.claims()?.sub ?? '');
  readonly username = computed<string>(() => this.claims()?.['preferred_username'] ?? '');
  /** La Gateway compare les rôles en majuscules : même règle ici. */
  readonly roles = computed<Role[]>(() => {
    const granted = (this.claims()?.realm_access?.roles ?? []).map((r) => r.toUpperCase());
    return ROLES.filter((r) => granted.includes(r));
  });
  /** Le chat relie acheteurs et vendeurs : un ADMIN n'y a pas accès, même s'il a un autre rôle. */
  readonly canChat = computed(() => this.hasAnyRole(['BUYER', 'SELLER']) && !this.hasRole('ADMIN'));

  /** Appelé par provideAppInitializer, avant le premier rendu. */
  async init(): Promise<void> {
    this.keycloak.onAuthSuccess = () => this.sync();
    this.keycloak.onAuthRefreshSuccess = () => this.sync();
    this.keycloak.onAuthLogout = () => this.sync();
    try {
      await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: window.location.origin + '/silent-check-sso.html',
        checkLoginIframe: false,
        messageReceiveTimeout: 5000,
      });
    } catch (error) {
      console.error('Keycloak injoignable', error);
      this.unavailable.set(true);
    }
    this.sync();
  }

  /** Redirige vers la page de connexion Keycloak, puis vers returnPath. */
  login(returnPath = '/dashboard'): Promise<void> {
    return this.keycloak.login({ redirectUri: window.location.origin + returnPath });
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: window.location.origin + '/' });
  }

  hasRole(role: Role): boolean {
    return this.roles().includes(role);
  }

  hasAnyRole(roles: readonly Role[]): boolean {
    return roles.some((r) => this.hasRole(r));
  }

  /** Token valable au moins 30 s, ou null si la session a expiré. */
  async freshToken(): Promise<string | null> {
    if (!this.keycloak.authenticated) {
      return null;
    }
    try {
      await this.keycloak.updateToken(30);
    } catch {
      // Refresh refusé ou Keycloak arrêté : le token courant reste utilisable jusqu'à son expiration.
      if (this.keycloak.token && !this.keycloak.isTokenExpired()) {
        return this.keycloak.token;
      }
      this.keycloak.clearToken();
      this.sync();
      return null;
    }
    return this.keycloak.token ?? null;
  }

  private sync(): void {
    this.claims.set(this.keycloak.authenticated ? (this.keycloak.tokenParsed ?? null) : null);
  }
}
