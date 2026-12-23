import { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/auth.guards';

export const ORDERS_ROUTES: Routes = [
  {
    path: 'cart',
    title: 'Panier · LocalCart',
    canActivate: [roleGuard(['BUYER'])],
    loadComponent: () => import('./pages/cart-page').then((m) => m.CartPage),
  },
  {
    path: 'orders',
    title: 'Commandes · LocalCart',
    canActivate: [roleGuard(['BUYER', 'SELLER', 'ADMIN'])],
    loadComponent: () => import('./pages/orders-page').then((m) => m.OrdersPage),
  },
  {
    path: 'orders/:id',
    title: 'Commande · LocalCart',
    canActivate: [roleGuard(['BUYER', 'SELLER', 'ADMIN'])],
    loadComponent: () => import('./pages/order-detail-page').then((m) => m.OrderDetailPage),
  },
];
