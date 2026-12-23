import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/auth/auth.guards';
import { Shell } from './layout/shell';

export const routes: Routes = [
  {
    path: '',
    component: Shell,
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'LocalCart',
        canActivate: [guestGuard],
        loadComponent: () => import('./home/home-page').then((m) => m.HomePage),
      },
      {
        path: 'dashboard',
        title: 'Tableau de bord · LocalCart',
        canActivate: [authGuard],
        loadComponent: () => import('./dashboard/dashboard-page').then((m) => m.DashboardPage),
      },
      // Un dossier par microservice : chacun ne modifie que ses propres routes.
      { path: 'catalog', loadChildren: () => import('./features/catalog/catalog.routes').then((m) => m.CATALOG_ROUTES) },
      { path: 'reviews', loadChildren: () => import('./features/reviews/reviews.routes').then((m) => m.REVIEWS_ROUTES) },
      { path: 'requests', loadChildren: () => import('./features/custom-requests/custom-requests.routes').then((m) => m.CUSTOM_REQUESTS_ROUTES) },
      { path: 'deliveries', loadChildren: () => import('./features/delivery/delivery.routes').then((m) => m.DELIVERY_ROUTES) },
      { path: 'chat', loadChildren: () => import('./features/chat/chat.routes').then((m) => m.CHAT_ROUTES) },
      // Ces deux modules exposent plusieurs URL de premier niveau.
      { path: '', loadChildren: () => import('./features/user-social/user-social.routes').then((m) => m.USER_SOCIAL_ROUTES) },
      { path: '', loadChildren: () => import('./features/orders/orders.routes').then((m) => m.ORDERS_ROUTES) },
      {
        path: '**',
        title: 'Page introuvable · LocalCart',
        loadComponent: () => import('./layout/not-found-page').then((m) => m.NotFoundPage),
      },
    ],
  },
];
