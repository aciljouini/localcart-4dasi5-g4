import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { ToastService } from '../toast/toast.service';
import { AuthService, Role } from './auth.service';

/** Réservé aux utilisateurs connectés : ouvre la page de connexion Keycloak sinon. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (auth.isLoggedIn()) {
    return true;
  }
  void auth.login(state.url);
  return false;
};

/** Page destinée aux visiteurs : un utilisateur connecté va directement à son dashboard. */
export const guestGuard: CanActivateFn = () =>
  inject(AuthService).isLoggedIn() ? inject(Router).createUrlTree(['/dashboard']) : true;

/** Chat : réservé aux acheteurs et aux vendeurs, un ADMIN est renvoyé vers son dashboard. */
export const chatGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (!auth.isLoggedIn()) {
    void auth.login(state.url);
    return false;
  }
  return auth.canChat() || inject(Router).createUrlTree(['/dashboard']);
};

/** Réservé aux utilisateurs ayant au moins un des rôles donnés. */
export function roleGuard(roles: readonly Role[]): CanActivateFn {
  return (_route, state) => {
    const auth = inject(AuthService);
    if (!auth.isLoggedIn()) {
      void auth.login(state.url);
      return false;
    }
    if (auth.hasAnyRole(roles)) {
      return true;
    }
    inject(ToastService).error(`Cette page est réservée au rôle ${roles.join(' ou ')}.`);
    return inject(Router).createUrlTree(['/dashboard']);
  };
}
