import { Component, computed, effect, inject, input, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { UserNameService } from '../../../core/users/user-name.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Field } from '../../../shared/ui/field';
import { PageHeader } from '../../../shared/ui/page-header';
import { Action, Loader } from '../../../shared/util/async-state';
import { notBlank } from '../../../shared/util/validators';
import { Order } from '../../orders/models/order.model';
import { OrderService } from '../../orders/services/order.service';
import { Zone } from '../models/zone.model';
import { DeliveryService } from '../services/delivery.service';
import { ZoneService } from '../services/zone.service';

@Component({
  selector: 'app-delivery-form-page',
  imports: [ReactiveFormsModule, MoneyPipe, Field, PageHeader],
  template: `
    <div class="mx-auto max-w-2xl">
      <app-page-header heading="Nouvelle livraison" backTo="/deliveries" backLabel="Livraisons" />
      <form class="card card-body space-y-4" [formGroup]="form" (ngSubmit)="submit()">
        <div class="flex items-start gap-3">
          <app-field class="flex-1" label="Numéro de commande" [control]="form.controls.orderId"><input class="input" formControlName="orderId" /></app-field>
          <button type="button" class="btn btn-secondary mt-6" [disabled]="action.busy() || !form.controls.orderId.value.trim()" (click)="prefill()">Reprendre la commande</button>
        </div>
        <app-field label="Identifiant du client" [control]="form.controls.customerId"><input class="input" formControlName="customerId" /></app-field>
        @if (isAdmin) {
          <app-field label="Identifiant du vendeur" [control]="form.controls.sellerId" hint="Une livraison par vendeur et par commande.">
            @if (sellers().length) {
              <select class="input" formControlName="sellerId">
                @for (seller of sellers(); track seller) {
                  <option [value]="seller">{{ names.name(seller) }}</option>
                }
              </select>
            } @else {
              <input class="input" formControlName="sellerId" />
            }
          </app-field>
        }
        <app-field label="Adresse de livraison" [control]="form.controls.deliveryAddress"><textarea class="input" rows="3" formControlName="deliveryAddress"></textarea></app-field>
        <app-field label="Zone" [control]="form.controls.zoneId" [hint]="zones.error() ?? (zones.data()?.length === 0 ? 'Aucune zone : un administrateur doit d’abord en créer une.' : 'La zone fixe les frais de livraison.')">
          <select class="input" formControlName="zoneId">
            <option [ngValue]="null" disabled>Choisir</option>
            @for (zone of zones.data() ?? []; track zone.id) {
              <option [ngValue]="zone.id">{{ zone.name }} ({{ zone.fee | money }})</option>
            }
          </select>
        </app-field>
        <div class="flex justify-end"><button type="submit" class="btn btn-primary" [disabled]="action.busy()">Créer la livraison</button></div>
      </form>
    </div>
  `,
})
export class DeliveryFormPage {
  private readonly auth = inject(AuthService);
  protected readonly names = inject(UserNameService);
  private readonly deliveries = inject(DeliveryService);
  private readonly orders = inject(OrderService);
  private readonly router = inject(Router);

  /** Paramètre d'URL ?orderId=, fourni par la page de détail d'une commande. */
  readonly orderId = input<string>();

  protected readonly isAdmin = this.auth.hasRole('ADMIN');
  protected readonly zones = new Loader<Zone[]>();
  protected readonly action = new Action();
  private readonly order = new Loader<Order>();
  protected readonly sellers = computed(() => [...new Set((this.order.data()?.items ?? []).map((i) => i.sellerId))]);

  protected readonly form = inject(NonNullableFormBuilder).group({
    orderId: ['', notBlank],
    customerId: ['', notBlank],
    sellerId: [this.isAdmin ? '' : this.auth.userId(), notBlank],
    deliveryAddress: ['', notBlank],
    zoneId: [null as number | null, Validators.required],
  });

  constructor() {
    this.zones.run(inject(ZoneService).list());
    effect(() => {
      const orderId = this.orderId();
      if (orderId) {
        untracked(() => {
          this.form.controls.orderId.setValue(orderId);
          this.prefill();
        });
      }
    });
  }

  protected prefill(): void {
    this.action.run(this.orders.getById(this.form.controls.orderId.value.trim()), {
      errors: { 404: 'Cette commande est introuvable.' },
      done: (order) => {
        this.order.data.set(order);
        this.form.patchValue({ customerId: order.customerId, deliveryAddress: order.deliveryAddress });
        if (this.isAdmin) {
          this.form.controls.sellerId.setValue(this.sellers()[0] ?? '');
        }
      },
    });
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    this.action.run(
      this.deliveries.create({
        orderId: value.orderId.trim(),
        customerId: value.customerId.trim(),
        sellerId: value.sellerId.trim(),
        deliveryAddress: value.deliveryAddress.trim(),
        zoneId: value.zoneId!,
      }),
      {
        success: 'Livraison créée.',
        done: (delivery) => void this.router.navigate(['/deliveries', delivery.id]),
      },
    );
  }
}
