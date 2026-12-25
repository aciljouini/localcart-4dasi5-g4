import { Routes } from '@angular/router';
import { chatGuard } from '../../core/auth/auth.guards';

export const CHAT_ROUTES: Routes = [
  {
    path: '',
    title: 'Chat · LocalCart',
    canActivate: [chatGuard],
    loadComponent: () => import('./pages/chat-page').then((m) => m.ChatPage),
  },
];
