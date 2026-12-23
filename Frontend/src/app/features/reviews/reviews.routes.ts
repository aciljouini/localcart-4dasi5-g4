import { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/auth.guards';

export const REVIEWS_ROUTES: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'moderation' },
  {
    path: 'moderation',
    title: 'Modération des avis · LocalCart',
    canActivate: [roleGuard(['ADMIN'])],
    loadComponent: () => import('./pages/moderation-page').then((m) => m.ModerationPage),
  },
];
