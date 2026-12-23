import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Badge } from '../../../shared/ui/badge';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { ProductRef } from '../../catalog/components/product-ref';
import { OrderTimeline } from '../components/order-timeline';
import { PaymentDialog } from '../components/payment-dialog';
import { ORDER_STATUS, Order } from '../models/order.model';
import { PAYMENT_METHODS, PAYMENT_STATUS, Payment } from '../models/payment.model';
import { OrderService } from '../services/order.service';
import { PaymentService } from '../services/payment.service';

@Component({
  selector: 'app-order-detail-page',
  imports: [DatePipe, RouterLink, MoneyPipe, Badge, PageHeader, State, UserLink, ProductRef, OrderTimeline, PaymentDialog],
  template: `
    <app-page-header [heading]="'Commande n° ' + id()" backTo="/orders" backLabel="Commandes">
      @if (order.data(); as o) {
        @if (canPay()) {
          <button type="button" class="btn btn-primary" (click)="paying.set(true)">Payer</button>
        }
        @if (canShip()) {
          <button type="button" class="btn btn-primary" [disabled]="action.busy()" (click)="advance('SHIPPED')">Marquer expédiée</button>
        }
        @if (canDeliver()) {
          <button type="button" class="btn btn-primary" [disabled]="action.busy()" (click)="advance('DELIVERED')">Marquer livrée</button>
        }
        @if (canCreateDelivery()) {
          <a class="btn btn-secondary" routerLink="/deliveries/new" [queryParams]="{ orderId: o.id }">Créer la livraison</a>
        }
        <a class="btn btn-secondary" routerLink="/deliveries" [queryParams]="{ orderId: o.id }">Suivre la livraison</a>
        @if (canCancel()) {
          <button type="button" class="btn btn-danger" [disabled]="action.busy()" (click)="cancel()">Annuler la commande</button>
        }
      }
    </app-page-header>

    <app-state class="card block empty:hidden" [loader]="order" (retry)="load()" />

    @if (order.data(); as o) {
      <div class="grid items-start gap-6 lg:grid-cols-3">
        <div class="space-y-6 lg:col-span-2">
          <section class="card">
            <h2 class="card-title px-5 pt-5 pb-2">Articles</h2>
            <div class="table-wrap">
              <table class="table">
                <thead><tr><th>Produit</th><th>Vendeur</th><th class="num">Prix unitaire</th><th class="num">Quantité</th><th class="num">Sous-total</th></tr></thead>
                <tbody>
                  @for (item of o.items; track item.id) {
                    <tr>
                      <td><app-product-ref [id]="item.productId" /></td>
                      <td class="whitespace-nowrap"><app-user-link [id]="item.sellerId" /></td>
                      <td class="num">{{ item.unitPrice | money }}</td>
                      <td class="num">{{ item.quantity }}</td>
                      <td class="num">{{ item.subtotal | money }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <p class="flex justify-between border-t border-slate-200 px-5 py-4 font-semibold text-slate-900">
              <span>Total</span><span class="tabular-nums">{{ o.totalAmount | money }}</span>
            </p>
          </section>

          <section class="card card-body">
            <div class="flex flex-wrap items-center justify-between gap-3">
              <h2 class="card-title">Paiement</h2>
              <div class="flex gap-2">
                @if (!payment.data()) {
                  <button type="button" class="btn btn-secondary btn-sm" [disabled]="payment.loading()" (click)="loadPayment()">Voir le paiement</button>
                }
                @if (canRefund()) {
                  <button type="button" class="btn btn-danger btn-sm" [disabled]="action.busy()" (click)="refund()">Rembourser</button>
                }
              </div>
            </div>
            @if (payment.data(); as p) {
              <dl class="mt-4 grid gap-4 text-sm sm:grid-cols-2">
                <div><dt class="text-slate-500">Statut</dt><dd class="mt-1"><app-badge [value]="p.status" [map]="paymentStatuses" /></dd></div>
                <div><dt class="text-slate-500">Montant</dt><dd class="mt-1">{{ p.amount | money }}</dd></div>
                <div><dt class="text-slate-500">Moyen</dt><dd class="mt-1">{{ methodLabel(p.method) }}</dd></div>
                <div><dt class="text-slate-500">Référence</dt><dd class="mt-1 text-xs break-all">{{ p.transactionRef }}</dd></div>
                @if (p.completedAt) {
                  <div><dt class="text-slate-500">Payé le</dt><dd class="mt-1">{{ p.completedAt | date: 'd MMM y, HH:mm' }}</dd></div>
                }
                @if (p.failureReason) {
                  <div><dt class="text-slate-500">Motif du refus</dt><dd class="mt-1">{{ p.failureReason }}</dd></div>
                }
                @if (p.refundedAt) {
                  <div><dt class="text-slate-500">Remboursé le</dt><dd class="mt-1">{{ p.refundedAt | date: 'd MMM y, HH:mm' }}</dd></div>
                  <div><dt class="text-slate-500">Motif</dt><dd class="mt-1">{{ p.refundReason }}</dd></div>
                }
              </dl>
            } @else {
              <p class="mt-3 text-sm text-slate-500">{{ payment.error() ?? 'Les détails du paiement ne sont pas affichés.' }}</p>
            }
          </section>
        </div>

        <aside class="space-y-6">
          <section class="card card-body">
            <div class="mb-4 flex items-center justify-between gap-2">
              <h2 class="card-title">Suivi</h2>
              <app-badge [value]="o.status" [map]="statuses" />
            </div>
            <app-order-timeline [order]="o" />
          </section>
          <section class="card card-body space-y-3 text-sm">
            <h2 class="card-title">Livraison</h2>
            <p class="break-words whitespace-pre-line">{{ o.deliveryAddress }}</p>
            <p class="text-slate-500">Client : <app-user-link [id]="o.customerId" /></p>
          </section>
        </aside>
      </div>

      @if (paying()) {
        <app-payment-dialog [order]="o" (closed)="paying.set(false)" (processed)="onPaymentProcessed()" />
      }
    }
  `,
})
export class OrderDetailPage {
  private readonly auth = inject(AuthService);
  private readonly orders = inject(OrderService);
  private readonly payments = inject(PaymentService);
  private readonly confirm = inject(ConfirmService);

  readonly id = input.required<string>();

  protected readonly statuses = ORDER_STATUS;
  protected readonly paymentStatuses = PAYMENT_STATUS;
  protected readonly order = new Loader<Order>({ 404: 'Cette commande est introuvable.' });
  protected readonly payment = new Loader<Payment>({ 404: "Aucun paiement n'a encore été effectué pour cette commande." });
  protected readonly action = new Action();
  protected readonly paying = signal(false);

  private readonly isAdmin = this.auth.hasRole('ADMIN');
  private readonly status = computed(() => this.order.data()?.status);
  private readonly isCustomer = computed(() => this.order.data()?.customerId === this.auth.userId());
  private readonly isSeller = computed(
    () =>
      this.auth.hasRole('SELLER') &&
      (this.order.data()?.items.some((i) => i.sellerId === this.auth.userId()) ?? false),
  );
  private readonly manages = computed(() => this.isAdmin || this.isSeller());

  // Mêmes règles que OrderServiceImpl.validateStatusTransition et Order.canBeCancelled.
  protected readonly canPay = computed(() => this.isCustomer() && this.status() === 'PENDING_PAYMENT');
  protected readonly canShip = computed(() => this.manages() && this.status() === 'CONFIRMED');
  protected readonly canDeliver = computed(() => this.manages() && this.status() === 'SHIPPED');
  protected readonly canCreateDelivery = computed(
    () => this.manages() && ['CONFIRMED', 'SHIPPED'].includes(this.status() ?? ''),
  );
  protected readonly canCancel = computed(
    () =>
      (this.isCustomer() || this.manages()) &&
      ['CREATED', 'PENDING_PAYMENT', 'CONFIRMED'].includes(this.status() ?? ''),
  );
  protected readonly canRefund = computed(() => this.manages() && this.payment.data()?.status === 'COMPLETED');

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.load());
    });
  }

  protected load(): void {
    this.order.run(this.orders.getById(this.id()), (order) => {
      // Tant que la commande n'est pas payée, un 404 sur le paiement est normal : on ne l'appelle pas d'office.
      if (order.confirmedAt) {
        this.loadPayment();
      }
    });
  }

  protected loadPayment(): void {
    this.payment.run(this.payments.get(Number(this.id())));
  }

  protected methodLabel(method: string): string {
    return (PAYMENT_METHODS as Record<string, string>)[method] ?? method;
  }

  protected onPaymentProcessed(): void {
    this.paying.set(false);
    this.load();
    this.loadPayment();
  }

  protected advance(status: 'SHIPPED' | 'DELIVERED'): void {
    this.action.run(this.orders.updateStatus(Number(this.id()), { status }), {
      success: status === 'SHIPPED' ? 'Commande marquée expédiée.' : 'Commande marquée livrée.',
      done: (order) => this.order.data.set(order),
      failed: () => this.load(),
    });
  }

  protected async cancel(): Promise<void> {
    const reason = await this.confirm.ask({
      title: 'Annuler la commande',
      message: 'Cette action est définitive. Si la commande est déjà payée, elle est remboursée automatiquement.',
      confirmLabel: 'Annuler la commande',
      danger: true,
      prompt: { label: 'Motif (facultatif)' },
    });
    if (reason === null) {
      return;
    }
    this.action.run(this.orders.cancel(Number(this.id()), reason), {
      success: 'Commande annulée.',
      done: () => this.load(),
      failed: () => this.load(),
    });
  }

  protected async refund(): Promise<void> {
    const reason = await this.confirm.ask({
      title: 'Rembourser le paiement',
      message: 'Le client est remboursé, mais le statut de la commande ne change pas.',
      confirmLabel: 'Rembourser',
      danger: true,
      prompt: { label: 'Motif du remboursement', required: true },
    });
    if (reason === null) {
      return;
    }
    this.action.run(this.payments.refund(Number(this.id()), reason), {
      success: 'Paiement remboursé.',
      done: () => this.loadPayment(),
    });
  }
}
