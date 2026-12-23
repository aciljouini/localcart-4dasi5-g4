import { Routes } from '@angular/router';
import { authGuard } from '../../core/auth/auth.guards';

export const USER_SOCIAL_ROUTES: Routes = [
  {
    path: 'feed',
    title: 'Feed · LocalCart',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/feed-page').then((m) => m.FeedPage),
  },
  {
    path: 'users/:id',
    title: 'Profil · LocalCart',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/user-page').then((m) => m.UserPage),
  },
];
