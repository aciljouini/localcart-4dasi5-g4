import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Badge } from '../../../shared/ui/badge';
import { Icon } from '../../../shared/ui/icon';
import { Modal } from '../../../shared/ui/modal';
import { PageHeader } from '../../../shared/ui/page-header';
import { Pager } from '../../../shared/ui/pager';
import { State } from '../../../shared/ui/state';
import { Loader } from '../../../shared/util/async-state';
import { RequestForm } from '../components/request-form';
import { QUOTE_STATUS, Quote } from '../models/quote.model';
import { CustomRequest, REQUEST_STATUS, RequestPage, RequestStatus } from '../models/request.model';
import { QuoteService } from '../services/quote.service';
import { RequestService } from '../services/request.service';

type Tab = 'mine' | 'all' | 'quotes';

@Component({
  selector: 'app-requests-page',
  imports: [DatePipe, RouterLink, MoneyPipe, Badge, Icon, Modal, PageHeader, Pager, State, RequestForm],
  template: `
    <app-page-header heading="Demandes sur mesure" subtitle="Décrivez un besoin, recevez des devis d'artisans">
      @if (isBuyer) {
        <button type="button" class="btn btn-primary" (click)="creating.set(true)"><app-icon name="plus" [size]="16" /> Publier une demande</button>
      }
    </app-page-header>

    <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap gap-1" role="group" aria-label="Choisir une liste">
        @for (item of tabs; track item.value) {
          <button type="button" class="tab" [class.tab-active]="tab() === item.value" [attr.aria-pressed]="tab() === item.value" (click)="select(item.value)">{{ item.label }}</button>
        }
      </div>
      @if (tab() === 'all') {
        <label class="flex items-center gap-2 text-sm">
          Statut
          <select class="input w-auto" (change)="filter($any($event.target).value)">
            <option value="">Tous</option>
            @for (status of statusKeys; track status) {
              <option [value]="status">{{ statuses[status].label }}</option>
            }
          </select>
        </label>
      } @else if (tab() === 'quotes') {
        <label class="flex items-center gap-2 text-sm">
          <input type="checkbox" class="size-4 accent-primary" [checked]="pendingOnly()" (change)="pendingOnly.set($any($event.target).checked); load()" />
          En attente seulement
        </label>
      }
    </div>

    <section class="card">
      @if (tab() === 'quotes') {
        <app-state [loader]="quotes" [empty]="quotes.data()?.length === 0 ? 'Vous n’avez envoyé aucun devis.' : ''" icon="request" (retry)="load()" />
        @if (quotes.data()?.length) {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Demande</th><th>Envoyé le</th><th class="num">Prix</th><th class="num">Délai</th><th>Valable jusqu'au</th><th>Statut</th></tr></thead>
              <tbody>
                @for (quote of quotes.data(); track quote.id) {
                  <tr>
                    <td><a class="link" [routerLink]="['/requests', quote.requestId]">Demande n° {{ quote.requestId }}</a></td>
                    <td class="whitespace-nowrap">{{ quote.createdAt | date: 'd MMM y' }}</td>
                    <td class="num">{{ quote.price | money }}</td>
                    <td class="num">{{ quote.deliveryDays }} j</td>
                    <td class="whitespace-nowrap">{{ quote.validUntil | date: 'd MMM y' }}</td>
                    <td><app-badge [value]="quote.status" [map]="quoteStatuses" /></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      } @else {
        @let source = tab() === 'mine' ? mine : all;
        <app-state [loader]="source" [empty]="source.data() && !rows().length ? 'Aucune demande à afficher.' : ''" icon="request" (retry)="load()" />
        @if (rows().length) {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Demande</th><th>Publiée le</th><th class="num">Budget</th><th>Date souhaitée</th><th class="num">Devis</th><th>Statut</th></tr></thead>
              <tbody>
                @for (request of rows(); track request.id) {
                  <tr>
                    <td class="min-w-48"><a class="link break-words" [routerLink]="['/requests', request.id]">{{ request.title }}</a></td>
                    <td class="whitespace-nowrap">{{ request.createdAt | date: 'd MMM y' }}</td>
                    <td class="num">{{ request.budget | money }}</td>
                    <td class="whitespace-nowrap">{{ request.desiredDate ? (request.desiredDate | date: 'd MMM y') : '—' }}</td>
                    <td class="num">{{ request.quotesCount ?? 0 }}</td>
                    <td><app-badge [value]="request.status" [map]="statuses" /></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
        @if (tab() === 'all' && all.data(); as page) {
          <app-pager [page]="page.number" [totalPages]="page.totalPages" (pageChange)="goTo($event)" />
        }
      }
    </section>

    <app-modal [open]="creating()" heading="Publier une demande" (closed)="creating.set(false)">
      @if (creating()) {
        <app-request-form (saved)="onCreated($event)" />
      }
    </app-modal>
  `,
})
export class RequestsPage {
  private readonly auth = inject(AuthService);
  private readonly requestService = inject(RequestService);
  private readonly quoteService = inject(QuoteService);
  private readonly router = inject(Router);

  protected readonly statuses = REQUEST_STATUS;
  protected readonly statusKeys = Object.keys(REQUEST_STATUS) as RequestStatus[];
  protected readonly quoteStatuses = QUOTE_STATUS;
  protected readonly isBuyer = this.auth.hasRole('BUYER');
  protected readonly tabs: { value: Tab; label: string }[] = [
    ...(this.isBuyer ? [{ value: 'mine' as Tab, label: 'Mes demandes' }] : []),
    // Le backend ne montre les demandes des autres clients qu'aux artisans et aux admins.
    ...(this.auth.hasAnyRole(['SELLER', 'ADMIN']) ? [{ value: 'all' as Tab, label: 'Toutes les demandes' }] : []),
    ...(this.auth.hasRole('SELLER') ? [{ value: 'quotes' as Tab, label: 'Mes devis' }] : []),
  ];

  /** Un ADMIN arrive sur toutes les demandes, même s'il est aussi acheteur. */
  protected readonly tab = signal<Tab>(this.auth.hasRole('ADMIN') ? 'all' : this.tabs[0].value);
  protected readonly creating = signal(false);
  protected readonly pendingOnly = signal(false);
  private readonly status = signal<RequestStatus | null>(null);
  private readonly pageIndex = signal(0);

  protected readonly mine = new Loader<CustomRequest[]>();
  protected readonly all = new Loader<RequestPage>();
  protected readonly quotes = new Loader<Quote[]>();
  protected readonly rows = computed(() => (this.tab() === 'mine' ? this.mine.data() : this.all.data()?.content) ?? []);

  constructor() {
    this.load();
  }

  protected load(): void {
    const me = this.auth.userId();
    switch (this.tab()) {
      case 'mine':
        return this.mine.run(this.requestService.listByCustomer(me));
      case 'all':
        return this.all.run(this.requestService.list(this.status(), this.pageIndex()));
      case 'quotes':
        return this.quotes.run(
          this.pendingOnly() ? this.quoteService.listPendingByArtisan(me) : this.quoteService.listByArtisan(me),
        );
    }
  }

  protected select(tab: Tab): void {
    this.tab.set(tab);
    // Le menu Statut est recréé vide à chaque changement d'onglet.
    this.status.set(null);
    this.pageIndex.set(0);
    this.load();
  }

  protected filter(status: RequestStatus | ''): void {
    this.status.set(status || null);
    this.goTo(0);
  }

  protected goTo(page: number): void {
    this.pageIndex.set(page);
    this.load();
  }

  protected onCreated(request: CustomRequest): void {
    this.creating.set(false);
    void this.router.navigate(['/requests', request.id]);
  }
}
