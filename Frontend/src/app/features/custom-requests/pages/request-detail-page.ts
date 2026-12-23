import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Badge } from '../../../shared/ui/badge';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Icon } from '../../../shared/ui/icon';
import { Modal } from '../../../shared/ui/modal';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { QuoteForm } from '../components/quote-form';
import { QuoteThread } from '../components/quote-thread';
import { RequestForm } from '../components/request-form';
import { QUOTE_STATUS, Quote } from '../models/quote.model';
import { CustomRequest, REQUEST_STATUS } from '../models/request.model';
import { QuoteService } from '../services/quote.service';
import { RequestService } from '../services/request.service';

@Component({
  selector: 'app-request-detail-page',
  imports: [DatePipe, MoneyPipe, Badge, Icon, Modal, PageHeader, State, UserLink, QuoteForm, QuoteThread, RequestForm],
  template: `
    <app-page-header [heading]="request.data()?.title ?? 'Demande'" backTo="/requests" backLabel="Demandes sur mesure">
      @if (isOwner() && isOpen()) {
        <button type="button" class="btn btn-secondary" (click)="editing.set(true)"><app-icon name="edit" [size]="16" /> Modifier</button>
      }
      @if (canDelete()) {
        <button type="button" class="btn btn-danger" [disabled]="action.busy()" (click)="remove()">Annuler la demande</button>
      }
    </app-page-header>

    <app-state class="card block empty:hidden" [loader]="request" (retry)="load()" />

    @if (request.data(); as r) {
      <div class="grid items-start gap-6 lg:grid-cols-3">
        <aside class="card card-body space-y-4 text-sm lg:order-last">
          <app-badge class="block" [value]="r.status" [map]="statuses" />
          <dl class="space-y-3">
            <div><dt class="text-slate-500">Client</dt><dd><app-user-link [id]="r.customerId" /></dd></div>
            <div><dt class="text-slate-500">Budget</dt><dd>{{ r.budget === null ? 'Non précisé' : (r.budget | money) }}</dd></div>
            <div><dt class="text-slate-500">Date souhaitée</dt><dd>{{ r.desiredDate ? (r.desiredDate | date: 'd MMMM y') : 'Non précisée' }}</dd></div>
            <div><dt class="text-slate-500">Publiée le</dt><dd>{{ r.createdAt | date: 'd MMM y, HH:mm' }}</dd></div>
            @if (r.orderId !== null) {
              <div><dt class="text-slate-500">Commande</dt><dd>N° {{ r.orderId }}</dd></div>
            }
          </dl>
        </aside>

        <div class="space-y-6 lg:col-span-2">
          <section class="card card-body">
            <h2 class="card-title">Description</h2>
            <p class="mt-3 text-sm leading-relaxed break-words whitespace-pre-line">{{ r.description }}</p>
            @if (r.attachments?.length) {
              <h3 class="mt-5 text-sm font-semibold">Pièces jointes</h3>
              <ul class="mt-2 space-y-1 text-sm">
                @for (file of r.attachments; track file.id) {
                  <li><a class="link break-all" [href]="file.fileUrl" target="_blank" rel="noopener noreferrer">{{ file.fileName }}</a></li>
                }
              </ul>
            }
          </section>

          @if (canQuote()) {
            <section class="card card-body">
              <h2 class="card-title mb-4">Proposer un devis</h2>
              <app-quote-form [requestId]="r.id" (sent)="load()" />
            </section>
          }

          <section class="card">
            <h2 class="card-title px-5 pt-5 pb-2">{{ seesAllQuotes() ? 'Devis reçus' : 'Mon devis' }}</h2>
            <app-state [loader]="quotes" [empty]="quotes.data() && !visibleQuotes().length ? emptyQuotes() : ''" icon="request" (retry)="load()" />
            <ul class="divide-y divide-slate-100">
              @for (quote of visibleQuotes(); track quote.id) {
                <li class="p-5">
                  <div class="flex flex-wrap items-start justify-between gap-3">
                    <div class="text-sm">
                      <p><app-user-link [id]="quote.artisanId" /><span class="text-slate-500"> le {{ quote.createdAt | date: 'd MMM y' }}</span></p>
                      <p class="mt-1 text-lg font-semibold text-slate-900 tabular-nums">{{ quote.price | money }}</p>
                      <p class="text-slate-500">Livré en {{ quote.deliveryDays }} jour{{ quote.deliveryDays > 1 ? 's' : '' }}, valable jusqu'au {{ quote.validUntil | date: 'd MMM y' }}</p>
                    </div>
                    <app-badge [value]="quote.status" [map]="quoteStatuses" />
                  </div>
                  @if (quote.message) {
                    <p class="mt-3 text-sm break-words whitespace-pre-line">{{ quote.message }}</p>
                  }
                  <div class="mt-4 flex flex-wrap gap-2">
                    <button type="button" class="btn btn-secondary btn-sm" [attr.aria-expanded]="openQuoteId() === quote.id" (click)="toggle(quote)">
                      <app-icon name="chat" [size]="14" /> {{ openQuoteId() === quote.id ? 'Masquer les messages' : 'Messages (' + (quote.messagesCount ?? 0) + ')' }}
                    </button>
                    @if (isOwner() && isOpen() && quote.status === 'PENDING') {
                      <button type="button" class="btn btn-primary btn-sm" [disabled]="action.busy()" (click)="accept(quote)">Accepter ce devis</button>
                    }
                  </div>
                  @if (openQuoteId() === quote.id) {
                    <app-quote-thread [quote]="quote" [customerId]="r.customerId" />
                  }
                </li>
              }
            </ul>
          </section>
        </div>
      </div>

      <app-modal [open]="editing()" heading="Modifier la demande" (closed)="editing.set(false)">
        @if (editing()) {
          <app-request-form [request]="r" (saved)="onEdited()" />
        }
      </app-modal>
    }
  `,
})
export class RequestDetailPage {
  private readonly auth = inject(AuthService);
  private readonly requests = inject(RequestService);
  private readonly quoteService = inject(QuoteService);
  private readonly confirm = inject(ConfirmService);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  protected readonly statuses = REQUEST_STATUS;
  protected readonly quoteStatuses = QUOTE_STATUS;
  protected readonly request = new Loader<CustomRequest>({ 404: 'Cette demande est introuvable.' });
  protected readonly quotes = new Loader<Quote[]>();
  protected readonly action = new Action();
  protected readonly editing = signal(false);
  protected readonly openQuoteId = signal<number | null>(null);

  protected readonly isOwner = computed(
    () => this.auth.hasRole('BUYER') && this.request.data()?.customerId === this.auth.userId(),
  );
  protected readonly isOpen = computed(() => ['OPEN', 'QUOTED'].includes(this.request.data()?.status ?? ''));
  /** Le backend refuse la suppression une fois un devis accepté. */
  protected readonly canDelete = computed(
    () => this.isOwner() && !['ACCEPTED', 'COMPLETED'].includes(this.request.data()?.status ?? ''),
  );
  protected readonly canQuote = computed(
    () =>
      this.auth.hasRole('SELLER') &&
      this.isOpen() &&
      this.request.data()?.customerId !== this.auth.userId() &&
      this.quotes.data() !== null &&
      !this.quotes.data()!.some((q) => q.artisanId === this.auth.userId()),
  );
  /** Un artisan ne voit que son propre devis, pas ceux de ses concurrents. */
  protected readonly seesAllQuotes = computed(() => this.isOwner() || this.auth.hasRole('ADMIN'));
  protected readonly visibleQuotes = computed(() =>
    (this.quotes.data() ?? []).filter((q) => this.seesAllQuotes() || q.artisanId === this.auth.userId()),
  );
  protected readonly emptyQuotes = computed(() =>
    this.seesAllQuotes() ? 'Aucun devis reçu pour le moment.' : "Vous n'avez pas envoyé de devis pour cette demande.",
  );

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.load());
    });
  }

  protected load(): void {
    this.request.run(this.requests.getById(this.id()));
    this.quotes.run(this.quoteService.listForRequest(this.id()));
  }

  protected toggle(quote: Quote): void {
    this.openQuoteId.update((id) => (id === quote.id ? null : quote.id));
  }

  protected onEdited(): void {
    this.editing.set(false);
    this.load();
  }

  protected async accept(quote: Quote): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Accepter ce devis',
      message: 'Les autres devis en attente seront automatiquement refusés. Ce choix est définitif.',
      confirmLabel: 'Accepter le devis',
    });
    if (answer !== null) {
      this.action.run(this.requests.acceptQuote(quote.requestId, quote.id, this.auth.userId()), {
        success: 'Devis accepté.',
        done: () => this.load(),
        failed: () => this.load(),
      });
    }
  }

  protected async remove(): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Annuler la demande',
      message: 'La demande et les devis reçus seront définitivement supprimés.',
      confirmLabel: 'Annuler la demande',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.requests.delete(Number(this.id()), this.auth.userId()), {
        success: 'Demande annulée.',
        done: () => void this.router.navigate(['/requests']),
      });
    }
  }
}
