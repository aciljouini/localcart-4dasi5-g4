import { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/auth.guards';

/** « manage » doit rester avant « :id ». */
export const CATALOG_ROUTES: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Catalogue · LocalCart',
    loadComponent: () => import('./pages/catalog-page').then((m) => m.CatalogPage),
  },
  {
    path: 'manage',
    canActivate: [roleGuard(['SELLER', 'ADMIN'])],
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Gérer les produits · LocalCart',
        loadComponent: () => import('./pages/manage-page').then((m) => m.ManagePage),
      },
      {
        path: 'new',
        title: 'Nouveau produit · LocalCart',
        loadComponent: () => import('./pages/product-form-page').then((m) => m.ProductFormPage),
      },
      {
        path: ':id/edit',
        title: 'Modifier le produit · LocalCart',
        loadComponent: () => import('./pages/product-form-page').then((m) => m.ProductFormPage),
      },
    ],
  },
  {
    path: ':id',
    title: 'Produit · LocalCart',
    loadComponent: () => import('./pages/product-detail-page').then((m) => m.ProductDetailPage),
  },
];
