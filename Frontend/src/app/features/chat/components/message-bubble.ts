import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { Icon } from '../../../shared/ui/icon';
import { Message } from '../models/chat.model';

const STATUS_LABELS = { SENT: 'Envoyé', DELIVERED: 'Distribué', READ: 'Lu' } as const;

@Component({
  selector: 'app-message-bubble',
  imports: [DatePipe, Icon],
  host: { class: 'flex flex-col', '[class]': "mine() ? 'items-end' : 'items-start'" },
  template: `
    <p
      class="max-w-[80%] rounded-2xl px-4 py-2 text-sm break-words whitespace-pre-line"
      [class]="mine() ? 'bg-primary text-white' : 'bg-slate-100 text-slate-900'"
    >{{ message().content }}</p>
    <p class="mt-1 flex items-center gap-1 px-1 text-xs text-slate-500">
      {{ message().sentAt | date: 'dd/MM/yyyy HH:mm' }}
      @if (mine()) {
        <span class="inline-flex" [class]="message().status === 'READ' ? 'text-primary' : 'text-slate-400'" [title]="statusLabel()">
          <app-icon name="check" [size]="14" />
          @if (message().status !== 'SENT') {
            <app-icon name="check" class="-ml-2" [size]="14" />
          }
          <span class="sr-only">{{ statusLabel() }}</span>
        </span>
      }
    </p>
  `,
})
export class MessageBubble {
  readonly message = input.required<Message>();
  readonly mine = input.required<boolean>();
  protected readonly statusLabel = computed(() => STATUS_LABELS[this.message().status]);
}
