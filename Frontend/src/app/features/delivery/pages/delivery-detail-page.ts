import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Badge } from '../../../shared/ui/badge';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Field } from '../../../shared/ui/field';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { TrackingHistoryView } from '../components/tracking-history';
import { Courier } from '../models/courier.model';
import { DELIVERY_STATUS, Delivery, DeliveryStatus, MAX_ATTEMPTS, TrackingHistory, nextStatuses } from '../models/delivery.model';
import { CourierService } from '../services/courier.service';
import { DeliveryService } from '../services/delivery.service';

@Component({
  selector: 'app-delivery-detail-page',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MoneyPipe, Badge, Field, PageHeader, State, UserLink, TrackingHistoryView],
  template: `
    <app-page-header [heading]="'Livraison n° ' + id()" backTo="/deliveries" backLabel="Livraisons">
      @if (canManage()) {
        @for (step of steps(); track step.status) {
          <button type="button" class="btn" [class]="step.danger ? 'btn-danger' : 'btn-primary'" [disabled]="action.busy()" (click)="advance(step.status, step.label)">{{ step.label }}</button>
        }
      }
      @if (isAdmin && delivery.data()) {
        <button type="button" class="btn btn-danger" [disabled]="action.busy()" (click)="remove()">Supprimer</button>
      }
    </app-page-header>

    <app-state class="card block empty:hidden" [loader]="delivery" (retry)="load()" />

    @if (delivery.data(); as d) {
      <div class="grid items-start gap-6 lg:grid-cols-3">
        <div class="space-y-6 lg:col-span-2">
          <section class="card card-body">
            <div class="flex items-center justify-between gap-3">
              <h2 class="card-title">Détails</h2>
              <app-badge [value]="d.status" [map]="statuses" />
            </div>
            <dl class="mt-4 grid gap-4 text-sm sm:grid-cols-2">
              <div><dt class="text-slate-500">Commande</dt><dd><a class="link" [routerLink]="['/orders', d.orderId]">N° {{ d.orderId }}</a></dd></div>
              <div><dt class="text-slate-500">Frais de livraison</dt><dd>{{ d.deliveryFee | money }}</dd></div>
              <div><dt class="text-slate-500">Client</dt><dd><app-user-link [id]="d.customerId" /></dd></div>
              <div><dt class="text-slate-500">Vendeur</dt><dd><app-user-link [id]="d.sellerId" /></dd></div>
              <div><dt class="text-slate-500">Zone</dt><dd>{{ d.zoneName ?? '—' }}</dd></div>
              <div><dt class="text-slate-500">Livreur</dt><dd>{{ d.courierName ?? 'Non affecté' }}</dd></div>
              <div><dt class="text-slate-500">Livraison estimée</dt><dd>{{ d.estimatedAt ? (d.estimatedAt | date: 'd MMM y, HH:mm') : '—' }}</dd></div>
              <div><dt class="text-slate-500">Livrée le</dt><dd>{{ d.deliveredAt ? (d.deliveredAt | date: 'd MMM y, HH:mm') : '—' }}</dd></div>
              <div><dt class="text-slate-500">Nouvelles tentatives</dt><dd>{{ d.attempts }} sur {{ maxAttempts }}</dd></div>
              <div class="sm:col-span-2"><dt class="text-slate-500">Adresse</dt><dd class="break-words whitespace-pre-line">{{ d.deliveryAddress }}</dd></div>
            </dl>
          </section>

          @if (canManage() && d.status === 'PENDING') {
            <section class="card card-body">
              <h2 class="card-title mb-4">Affecter un livreur</h2>
              <app-state [loader]="couriers" [empty]="couriers.data() && !available().length ? 'Aucun livreur disponible.' : ''" icon="truck" (retry)="loadCouriers()" />
              @if (available().length) {
                <form class="space-y-4" [formGroup]="form" (ngSubmit)="assign()">
                  <div class="grid gap-4 sm:grid-cols-2">
                    <app-field label="Livreur" [control]="form.controls.courierId">
                      <select class="input" formControlName="courierId">
                        <option [ngValue]="null" disabled>Choisir</option>
                        @for (courier of available(); track courier.id) {
                          <option [ngValue]="courier.id">{{ courier.name }} ({{ courier.zoneName ?? 'sans zone' }})</option>
                        }
                      </select>
                    </app-field>
                    <app-field label="Livraison estimée (facultatif)" [control]="form.controls.estimatedAt"><input class="input" type="datetime-local" formControlName="estimatedAt" /></app-field>
                  </div>
                  <div class="flex justify-end"><button type="submit" class="btn btn-primary" [disabled]="action.busy()">Affecter</button></div>
                </form>
              }
            </section>
          }
        </div>

        <section class="card card-body">
          <h2 class="card-title mb-4">Historique de suivi</h2>
          <app-state [loader]="tracking" [empty]="tracking.data()?.events?.length === 0 ? 'Aucun événement.' : ''" icon="pin" (retry)="loadTracking()" />
          @if (tracking.data(); as history) {
            <app-tracking-history [events]="history.events" />
          }
        </section>
      </div>
    }
  `,
})
export class DeliveryDetailPage {
  private readonly auth = inject(AuthService);
  private readonly service = inject(DeliveryService);
  private readonly courierService = inject(CourierService);
  private readonly confirm = inject(ConfirmService);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  protected readonly statuses = DELIVERY_STATUS;
  protected readonly maxAttempts = MAX_ATTEMPTS;
  protected readonly isAdmin = this.auth.hasRole('ADMIN');
  protected readonly delivery = new Loader<Delivery>({ 404: 'Cette livraison est introuvable.' });
  protected readonly tracking = new Loader<TrackingHistory>();
  protected readonly couriers = new Loader<Courier[]>();
  protected readonly action = new Action();

  protected readonly canManage = computed(
    () => this.isAdmin || (this.auth.hasRole('SELLER') && this.delivery.data()?.sellerId === this.auth.userId()),
  );
  protected readonly steps = computed(() => {
    const delivery = this.delivery.data();
    return delivery ? nextStatuses(delivery) : [];
  });
  /** Livreurs disponibles, ceux de la zone de livraison en premier. */
  protected readonly available = computed(() => {
    const zoneId = this.delivery.data()?.zoneId;
    return (this.couriers.data() ?? [])
      .filter((c) => c.available)
      .sort((a, b) => Number(b.zoneId === zoneId) - Number(a.zoneId === zoneId));
  });
  protected readonly form = inject(NonNullableFormBuilder).group({
    courierId: [null as number | null, Validators.required],
    estimatedAt: [''],
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.load());
    });
  }

  protected load(): void {
    this.delivery.run(this.service.getById(this.id()), (delivery) => {
      if (delivery.status === 'PENDING' && this.canManage()) {
        this.loadCouriers();
      }
    });
    this.loadTracking();
  }

  protected loadTracking(): void {
    this.tracking.run(this.service.tracking(this.id()));
  }

  protected loadCouriers(): void {
    this.couriers.run(this.courierService.list());
  }

  protected assign(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { courierId, estimatedAt } = this.form.getRawValue();
    this.action.run(this.service.assign(Number(this.id()), { courierId: courierId!, estimatedAt: estimatedAt || null }), {
      success: 'Livreur affecté.',
      done: () => this.load(),
      failed: () => this.load(),
    });
  }

  protected async advance(status: DeliveryStatus, label: string): Promise<void> {
    const note = await this.confirm.ask({
      title: label,
      message: `Nouveau statut : ${DELIVERY_STATUS[status].label.toLowerCase()}. Le client le verra dans son suivi.`,
      confirmLabel: 'Confirmer',
      danger: status === 'CANCELLED' || status === 'FAILED' || status === 'RETURNED',
      prompt: { label: 'Note (facultatif)' },
    });
    if (note !== null) {
      this.action.run(this.service.updateStatus(Number(this.id()), { status, note: note || null }), {
        success: 'Statut mis à jour.',
        done: () => this.load(),
        failed: () => this.load(),
      });
    }
  }

  protected async remove(): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Supprimer la livraison',
      message: 'La livraison et son historique de suivi seront définitivement supprimés.',
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.service.delete(Number(this.id())), {
        success: 'Livraison supprimée.',
        done: () => void this.router.navigate(['/deliveries']),
      });
    }
  }
}
