import { Role } from '../core/auth/auth.service';
import { IconName } from '../shared/ui/icon';

export interface NavItem {
  label: string;
  /** Libellé pour un ADMIN, qui voit les données de toute la plateforme. */
  adminLabel?: string;
  path: string;
  icon: IconName;
  /** public : visible sans connexion ; roles : au moins un rôle requis ; sinon : connecté. */
  public?: boolean;
  /** Visible seulement sans connexion. */
  guestOnly?: boolean;
  roles?: Role[];
  exact?: boolean;
  /** Sous-entrée : affichée en retrait sous l'entrée précédente. */
  child?: boolean;
  /** Entrée du chat : masquée si l'utilisateur n'y a pas accès, affiche le nombre de messages non lus. */
  chat?: boolean;
}

export const NAV: { label: string; items: NavItem[] }[] = [
  {
    label: 'Général',
    items: [
      { label: 'Accueil', path: '/', icon: 'home', guestOnly: true, exact: true },
      { label: 'Dashboard', path: '/dashboard', icon: 'dashboard' },
      { label: 'Feed', path: '/feed', icon: 'feed' },
      { label: 'Chat', path: '/chat', icon: 'chat', chat: true },
    ],
  },
  {
    label: 'Boutique',
    items: [
      { label: 'Catalogue', path: '/catalog', icon: 'store', public: true, exact: true },
      { label: 'Gérer mes produits', adminLabel: 'Gérer les produits', path: '/catalog/manage', icon: 'box', roles: ['SELLER', 'ADMIN'] },
      { label: 'Panier', path: '/cart', icon: 'cart', roles: ['BUYER'] },
      { label: 'Commandes', path: '/orders', icon: 'orders', roles: ['BUYER', 'SELLER', 'ADMIN'] },
    ],
  },
  {
    label: 'Services',
    items: [
      { label: 'Demandes sur mesure', path: '/requests', icon: 'request', roles: ['BUYER', 'SELLER', 'ADMIN'] },
      { label: 'Livraisons', path: '/deliveries', icon: 'truck', roles: ['BUYER', 'SELLER', 'ADMIN'] },
      { label: 'Avis & Notes', path: '/reviews', icon: 'star', exact: true },
      { label: 'Modération', path: '/reviews/moderation', icon: 'shield', roles: ['ADMIN'], child: true },
    ],
  },
];
