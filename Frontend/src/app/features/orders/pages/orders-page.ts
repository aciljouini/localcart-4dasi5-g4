import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Badge } from '../../../shared/ui/badge';
import { Field } from '../../../shared/ui/field';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Loader } from '../../../shared/util/async-state';
import { integer } from '../../../shared/util/validators';
import { ORDER_STATUS, Order } from '../models/order.model';
import { OrderService } from '../services/order.service';

@Component({
  selector: 'app-orders-page',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MoneyPipe, Badge, Field, PageHeader, State],
  template: `
    <app-page-header heading="Commandes" />

    @if (canLookup) {
      <form class="card card-body mb-6 flex flex-wrap items-start gap-3" (submit)="open($event)">
        <app-field class="w-full max-w-xs" label="Ouvrir une commande" [control]="number" hint="Saisissez le numéro de commande à traiter.">
          <input class="input" type="number" min="1" [formControl]="number" placeholder="Numéro" />
        </app-field>
        <button type="submit" class="btn btn-primary mt-6">Ouvrir</button>
      </form>
    }

    @if (isBuyer) {
      <section class="card">
        <h2 class="card-title px-5 pt-5 pb-2">Mes achats</h2>
        <app-state [loader]="orders" [empty]="orders.data()?.length === 0 ? 'Vous n’avez pas encore passé de commande.' : ''" icon="orders" (retry)="load()">
          <a routerLink="/catalog" class="btn btn-primary btn-sm">Parcourir le catalogue</a>
        </app-state>
        @if (orders.data()?.length) {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Commande</th><th>Date</th><th class="num">Articles</th><th class="num">Total</th><th>Statut</th></tr></thead>
              <tbody>
                @for (order of orders.data(); track order.id) {
                  <tr>
                    <td><a class="link" [routerLink]="['/orders', order.id]">N° {{ order.id }}</a></td>
                    <td class="whitespace-nowrap">{{ order.createdAt | date: 'd MMM y, HH:mm' }}</td>
                    <td class="num">{{ order.items.length }}</td>
                    <td class="num">{{ order.totalAmount | money }}</td>
                    <td><app-badge [value]="order.status" [map]="statuses" /></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    }
  `,
})
export class OrdersPage {
  private readonly auth = inject(AuthService);
  private readonly service = inject(OrderService);
  private readonly router = inject(Router);

  protected readonly statuses = ORDER_STATUS;
  protected readonly isBuyer = this.auth.hasRole('BUYER');
  /** order-service n'a pas de liste par vendeur : vendeurs et admins ouvrent une commande par son numéro. */
  protected readonly canLookup = this.auth.hasAnyRole(['SELLER', 'ADMIN']);
  protected readonly orders = new Loader<Order[]>();
  protected readonly number = new FormControl<number | null>(null, [Validators.required, Validators.min(1), integer]);

  constructor() {
    if (this.isBuyer) {
      this.load();
    }
  }

  protected load(): void {
    this.orders.run(this.service.listByCustomer(this.auth.userId()));
  }

  protected open(event: Event): void {
    event.preventDefault();
    this.number.markAsTouched();
    if (this.number.valid) {
      void this.router.navigate(['/orders', this.number.value]);
    }
  }
}
