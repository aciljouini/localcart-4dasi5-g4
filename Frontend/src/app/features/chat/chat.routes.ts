import { Routes } from '@angular/router';
import { authGuard } from '../../core/auth/auth.guards';

export const CHAT_ROUTES: Routes = [
  {
    path: '',
    title: 'Chat · LocalCart',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/chat-page').then((m) => m.ChatPage),
  },
];
