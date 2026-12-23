import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Field } from '../../../shared/ui/field';
import { PageHeader } from '../../../shared/ui/page-header';
import { Action } from '../../../shared/util/async-state';
import { integer, notBlank } from '../../../shared/util/validators';
import { DeliveryTabs } from '../components/delivery-tabs';
import { DeliveryQuote } from '../models/delivery.model';
import { DeliveryService } from '../services/delivery.service';

@Component({
  selector: 'app-delivery-quote-page',
  imports: [ReactiveFormsModule, MoneyPipe, Field, PageHeader, DeliveryTabs],
  template: `
    <app-page-header heading="Estimer les frais de livraison" />
    <app-delivery-tabs />
    <div class="grid max-w-3xl items-start gap-6 sm:grid-cols-2">
      <form class="card card-body space-y-4" [formGroup]="form" (ngSubmit)="submit()">
        <app-field label="Ville" [control]="form.controls.city"><input class="input" formControlName="city" /></app-field>
        <app-field label="Nombre de vendeurs" [control]="form.controls.sellerCount" hint="Chaque vendeur expédie son propre colis."><input class="input" type="number" min="1" step="1" formControlName="sellerCount" /></app-field>
        <button type="submit" class="btn btn-primary w-full" [disabled]="action.busy()">Estimer</button>
      </form>
      @if (quote(); as q) {
        <section class="card card-body" aria-live="polite">
          <h2 class="card-title">Zone {{ q.zone }}</h2>
          <p class="mt-3 text-3xl font-semibold text-slate-900 tabular-nums">{{ q.totalFee | money }}</p>
          <p class="mt-1 text-sm text-slate-500">soit {{ q.feePerParcel | money }} par colis</p>
        </section>
      }
    </div>
  `,
})
export class DeliveryQuotePage {
  private readonly service = inject(DeliveryService);
  protected readonly action = new Action();
  protected readonly quote = signal<DeliveryQuote | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    city: ['', notBlank],
    sellerCount: [1 as number | null, [Validators.required, Validators.min(1), integer]],
  });

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { city, sellerCount } = this.form.getRawValue();
    this.quote.set(null);
    this.action.run(this.service.quote({ city: city.trim(), sellerCount: sellerCount! }), {
      errors: { 404: "Cette ville n'est pas desservie." },
      done: (quote) => this.quote.set(quote),
    });
  }
}
