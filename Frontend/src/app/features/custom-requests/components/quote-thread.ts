import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, untracked } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { AuthService } from '../../../core/auth/auth.service';
import { Field } from '../../../shared/ui/field';
import { State } from '../../../shared/ui/state';
import { Action, Loader } from '../../../shared/util/async-state';
import { notBlank } from '../../../shared/util/validators';
import { MessageSenderType, Quote, QuoteMessage } from '../models/quote.model';
import { QuoteService } from '../services/quote.service';

/** Fil de négociation d'un devis entre le client de la demande et l'artisan du devis. */
@Component({
  selector: 'app-quote-thread',
  imports: [DatePipe, ReactiveFormsModule, Field, State],
  template: `
    <div class="mt-4 rounded-xl bg-slate-50 p-4">
      <app-state [loader]="messages" [empty]="messages.data()?.length === 0 ? 'Aucun message pour ce devis.' : ''" icon="chat" (retry)="load()" />
      <ul class="space-y-3">
        @for (message of messages.data() ?? []; track message.id) {
          <li class="flex" [class.justify-end]="message.senderId === auth.userId()">
            <div class="max-w-[85%] rounded-xl px-4 py-2 text-sm" [class]="message.senderId === auth.userId() ? 'bg-primary text-white' : 'bg-white text-slate-800 shadow-card'">
              <p class="break-words whitespace-pre-line">{{ message.content }}</p>
              <p class="mt-1 text-xs opacity-80">{{ message.senderType === 'CUSTOMER' ? 'Client' : 'Artisan' }}, {{ message.sentAt | date: 'd MMM, HH:mm' }}</p>
            </div>
          </li>
        }
      </ul>
      @if (senderType() && current()?.status === 'PENDING') {
        <form class="mt-4 space-y-2" (submit)="send($event)">
          <app-field label="Votre message" [control]="content"><textarea class="input" rows="2" [formControl]="content"></textarea></app-field>
          <div class="flex justify-end"><button type="submit" class="btn btn-primary btn-sm" [disabled]="action.busy()">Envoyer</button></div>
        </form>
      } @else if (current() && current()!.status !== 'PENDING') {
        <p class="mt-4 text-xs text-slate-500">La négociation est close : ce devis n'est plus en attente.</p>
      }
    </div>
  `,
})
export class QuoteThread {
  protected readonly auth = inject(AuthService);
  private readonly quotes = inject(QuoteService);

  readonly quote = input.required<Quote>();
  readonly customerId = input.required<string>();

  protected readonly messages = new Loader<QuoteMessage[]>();
  /** Relu à l'ouverture : le statut a pu changer depuis l'affichage de la liste. */
  private readonly fresh = new Loader<Quote>();
  protected readonly current = computed(() => this.fresh.data() ?? this.quote());
  protected readonly action = new Action();
  protected readonly content = new FormControl('', { nonNullable: true, validators: notBlank });
  protected readonly senderType = computed<MessageSenderType | null>(() => {
    const me = this.auth.userId();
    return me === this.customerId() ? 'CUSTOMER' : me === this.quote().artisanId ? 'SELLER' : null;
  });

  constructor() {
    effect(() => {
      this.quote();
      untracked(() => this.load());
    });
  }

  protected load(): void {
    this.fresh.run(this.quotes.getById(this.quote().id));
    this.messages.run(this.quotes.messages(this.quote().id));
  }

  protected send(event: Event): void {
    event.preventDefault();
    this.content.markAsTouched();
    const type = this.senderType();
    if (this.content.invalid || !type) {
      return;
    }
    this.action.run(this.quotes.sendMessage(this.quote().id, this.auth.userId(), type, this.content.value.trim()), {
      done: (message) => {
        this.messages.data.update((list) => [...(list ?? []), message]);
        this.content.reset();
      },
      failed: () => this.load(),
    });
  }
}
