import { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/auth.guards';

export const CUSTOM_REQUESTS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard(['BUYER', 'SELLER', 'ADMIN'])],
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Demandes sur mesure · LocalCart',
        loadComponent: () => import('./pages/requests-page').then((m) => m.RequestsPage),
      },
      {
        path: ':id',
        title: 'Demande · LocalCart',
        loadComponent: () => import('./pages/request-detail-page').then((m) => m.RequestDetailPage),
      },
    ],
  },
];
