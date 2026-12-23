import { Routes } from '@angular/router';
import { authGuard, roleGuard } from '../../core/auth/auth.guards';

export const REVIEWS_ROUTES: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Avis & Notes · LocalCart',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/reviews-page').then((m) => m.ReviewsPage),
  },
  {
    path: 'moderation',
    title: 'Modération des avis · LocalCart',
    canActivate: [roleGuard(['ADMIN'])],
    loadComponent: () => import('./pages/moderation-page').then((m) => m.ModerationPage),
  },
];
