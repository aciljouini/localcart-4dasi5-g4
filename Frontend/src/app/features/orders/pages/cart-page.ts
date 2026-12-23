import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Action, Loader } from '../../../shared/util/async-state';
import { notBlank } from '../../../shared/util/validators';
import { ProductRef } from '../../catalog/components/product-ref';
import { Cart, CartItem } from '../models/cart.model';
import { CartService } from '../services/cart.service';
import { OrderService } from '../services/order.service';

@Component({
  selector: 'app-cart-page',
  imports: [ReactiveFormsModule, RouterLink, MoneyPipe, Field, Icon, PageHeader, State, ProductRef],
  template: `
    <app-page-header heading="Panier" />
    <div class="grid items-start gap-6 lg:grid-cols-3">
      <section class="card lg:col-span-2">
        <app-state [loader]="cart" [empty]="cart.data()?.items?.length === 0 ? 'Votre panier est vide.' : ''" icon="cart" (retry)="load()">
          <a routerLink="/catalog" class="btn btn-primary btn-sm">Parcourir le catalogue</a>
        </app-state>
        @if (cart.data()?.items?.length) {
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr><th>Produit</th><th class="num">Prix unitaire</th><th class="num">Quantité</th><th class="num">Sous-total</th><th><span class="sr-only">Actions</span></th></tr>
              </thead>
              <tbody>
                @for (item of cart.data()!.items; track item.id) {
                  <tr>
                    <td><app-product-ref [id]="item.productId" /></td>
                    <td class="num">{{ item.unitPrice | money }}</td>
                    <td class="num">{{ item.quantity }}</td>
                    <td class="num font-medium text-slate-900">{{ item.subtotal | money }}</td>
                    <td class="text-right">
                      <button type="button" class="btn btn-ghost px-2" aria-label="Retirer du panier" [disabled]="action.busy()" (click)="remove(item)">
                        <app-icon name="trash" />
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      @if (cart.data(); as c) {
        @if (c.items.length) {
          <form class="card card-body space-y-4" (submit)="checkout($event)">
            <h2 class="card-title">Passer commande</h2>
            <dl class="flex justify-between text-sm">
              <dt>Total ({{ c.totalItems }} article{{ c.totalItems > 1 ? 's' : '' }})</dt>
              <dd class="text-lg font-semibold text-slate-900 tabular-nums">{{ c.totalAmount | money }}</dd>
            </dl>
            <app-field label="Adresse de livraison" [control]="address">
              <textarea class="input" rows="3" [formControl]="address" autocomplete="street-address"></textarea>
            </app-field>
            <p class="text-xs text-slate-500">Le stock et les prix sont vérifiés auprès du catalogue au moment de commander.</p>
            <button type="submit" class="btn btn-primary w-full" [disabled]="action.busy()">Commander</button>
          </form>
        }
      }
    </div>
  `,
})
export class CartPage {
  private readonly auth = inject(AuthService);
  private readonly carts = inject(CartService);
  private readonly orders = inject(OrderService);
  private readonly router = inject(Router);

  protected readonly cart = new Loader<Cart>();
  protected readonly action = new Action();
  protected readonly address = new FormControl('', { nonNullable: true, validators: notBlank });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.cart.run(this.carts.get(this.auth.userId()));
  }

  protected remove(item: CartItem): void {
    this.action.run(this.carts.removeItem(this.auth.userId(), item.id), {
      success: 'Article retiré du panier.',
      done: () => this.load(),
      failed: () => this.load(),
    });
  }

  protected checkout(event: Event): void {
    event.preventDefault();
    this.address.markAsTouched();
    if (this.address.invalid) {
      return;
    }
    this.action.run(
      this.orders.create({ customerId: this.auth.userId(), deliveryAddress: this.address.value.trim() }),
      {
        success: 'Commande créée. Il reste à la payer.',
        errors: {
          404: "Un produit du panier n'est plus au catalogue. Retirez-le puis réessayez.",
          409: 'Stock insuffisant pour au moins un article. Votre panier est conservé : réduisez les quantités puis réessayez.',
          503: "Le catalogue est indisponible : impossible de vérifier le stock. Votre panier est conservé, réessayez dans quelques instants.",
        },
        done: (order) => void this.router.navigate(['/orders', order.id]),
      },
    );
  }
}
