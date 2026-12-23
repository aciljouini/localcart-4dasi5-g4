import { Component } from '@angular/core';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';

@Component({
  selector: 'app-chat-page',
  imports: [Icon, PageHeader],
  template: `
    <app-page-header heading="Chat" />
    <div class="card card-body flex flex-col items-center gap-4 py-16 text-center">
      <span class="grid size-12 place-items-center rounded-full bg-primary-100 text-primary-700"><app-icon name="chat" [size]="24" /></span>
      <h2 class="text-lg font-semibold">En cours de développement</h2>
      <p class="max-w-md text-sm text-slate-500">La messagerie entre acheteurs et vendeurs arrivera avec le service de chat.</p>
    </div>
  `,
})
export class ChatPage {}
