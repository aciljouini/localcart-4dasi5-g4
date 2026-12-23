import { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/auth.guards';

/** Les chemins fixes doivent rester avant « :id ». */
export const DELIVERY_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard(['BUYER', 'SELLER', 'ADMIN'])],
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Livraisons · LocalCart',
        loadComponent: () => import('./pages/deliveries-page').then((m) => m.DeliveriesPage),
      },
      {
        path: 'new',
        title: 'Nouvelle livraison · LocalCart',
        canActivate: [roleGuard(['SELLER', 'ADMIN'])],
        loadComponent: () => import('./pages/delivery-form-page').then((m) => m.DeliveryFormPage),
      },
      {
        path: 'quote',
        title: 'Frais de livraison · LocalCart',
        loadComponent: () => import('./pages/quote-page').then((m) => m.DeliveryQuotePage),
      },
      {
        path: 'couriers',
        title: 'Livreurs · LocalCart',
        canActivate: [roleGuard(['ADMIN'])],
        loadComponent: () => import('./pages/couriers-page').then((m) => m.CouriersPage),
      },
      {
        path: 'zones',
        title: 'Zones de livraison · LocalCart',
        canActivate: [roleGuard(['ADMIN'])],
        loadComponent: () => import('./pages/zones-page').then((m) => m.ZonesPage),
      },
      {
        path: ':id',
        title: 'Livraison · LocalCart',
        loadComponent: () => import('./pages/delivery-detail-page').then((m) => m.DeliveryDetailPage),
      },
    ],
  },
];
