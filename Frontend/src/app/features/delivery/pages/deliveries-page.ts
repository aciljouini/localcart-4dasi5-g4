import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, untracked } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Badge } from '../../../shared/ui/badge';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Loader } from '../../../shared/util/async-state';
import { OrderService } from '../../orders/services/order.service';
import { DeliveryTabs } from '../components/delivery-tabs';
import { DELIVERY_STATUS, Delivery } from '../models/delivery.model';
import { DeliveryService } from '../services/delivery.service';

/** Nombre de commandes récentes dont on cherche les livraisons pour un acheteur (un appel par commande). */
const BUYER_ORDERS = 20;

@Component({
  selector: 'app-deliveries-page',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MoneyPipe, Badge, Field, Icon, PageHeader, State, DeliveryTabs],
  template: `
    <app-page-header heading="Livraisons" [subtitle]="subtitle()">
      @if (canManage) {
        <a routerLink="/deliveries/new" class="btn btn-primary"><app-icon name="plus" [size]="16" /> Nouvelle livraison</a>
      }
    </app-page-header>
    <app-delivery-tabs />

    <form class="card card-body mb-6 flex flex-wrap items-start gap-3" (submit)="search($event)">
      <app-field class="w-full max-w-xs" label="Rechercher par commande" [control]="order"><input class="input" [formControl]="order" placeholder="Numéro de commande" /></app-field>
      <button type="submit" class="btn btn-secondary mt-6">Rechercher</button>
      @if (orderId()) {
        <a class="btn btn-ghost mt-6" routerLink="/deliveries">Tout afficher</a>
      }
    </form>

    <section class="card">
      <app-state [loader]="deliveries" [empty]="deliveries.data()?.length === 0 ? 'Aucune livraison à afficher.' : ''" icon="truck" (retry)="load()" />
      @if (deliveries.data()?.length) {
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th>Livraison</th><th>Commande</th><th>Créée le</th><th>Zone</th><th>Livreur</th><th class="num">Frais</th><th>Statut</th></tr></thead>
            <tbody>
              @for (delivery of deliveries.data(); track delivery.id) {
                <tr>
                  <td><a class="link" [routerLink]="['/deliveries', delivery.id]">N° {{ delivery.id }}</a></td>
                  <td>{{ delivery.orderId }}</td>
                  <td class="whitespace-nowrap">{{ delivery.createdAt | date: 'd MMM y' }}</td>
                  <td>{{ delivery.zoneName ?? '—' }}</td>
                  <td>{{ delivery.courierName ?? '—' }}</td>
                  <td class="num">{{ delivery.deliveryFee | money }}</td>
                  <td><app-badge [value]="delivery.status" [map]="statuses" /></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `,
})
export class DeliveriesPage {
  private readonly auth = inject(AuthService);
  private readonly service = inject(DeliveryService);
  private readonly orders = inject(OrderService);
  private readonly router = inject(Router);

  /** Paramètre d'URL ?orderId= */
  readonly orderId = input<string>();

  protected readonly statuses = DELIVERY_STATUS;
  protected readonly canManage = this.auth.hasAnyRole(['SELLER', 'ADMIN']);
  private readonly isAdmin = this.auth.hasRole('ADMIN');
  protected readonly deliveries = new Loader<Delivery[]>();
  protected readonly order = new FormControl('', { nonNullable: true });
  protected readonly subtitle = computed(() => {
    if (this.orderId()) return `Commande n° ${this.orderId()}`;
    if (this.isAdmin) return 'Toutes les livraisons';
    return this.canManage ? 'Vos expéditions' : 'Vos commandes récentes';
  });

  constructor() {
    effect(() => {
      this.order.setValue(this.orderId() ?? '');
      untracked(() => this.load());
    });
  }

  protected load(): void {
    this.deliveries.run(
      this.source().pipe(map((list) => [...list].sort((a, b) => b.createdAt.localeCompare(a.createdAt)))),
    );
  }

  protected search(event: Event): void {
    event.preventDefault();
    void this.router.navigate(['/deliveries'], { queryParams: { orderId: this.order.value.trim() || null } });
  }

  private source(): Observable<Delivery[]> {
    const me = this.auth.userId();
    const orderId = this.orderId();
    if (orderId) {
      return this.service
        .listByOrder(orderId)
        .pipe(map((list) => list.filter((d) => this.isAdmin || d.customerId === me || d.sellerId === me)));
    }
    if (this.isAdmin) {
      return this.service.list();
    }
    if (this.canManage) {
      return this.service.listBySeller(me);
    }
    // Pas d'endpoint « livraisons d'un client » : on passe par ses commandes payées.
    return this.orders.listByCustomer(me).pipe(
      map((orders) => orders.filter((o) => o.confirmedAt).slice(0, BUYER_ORDERS)),
      switchMap((orders) =>
        orders.length ? forkJoin(orders.map((o) => this.service.listByOrder(String(o.id)))) : of([]),
      ),
      map((lists) => lists.flat()),
    );
  }
}
