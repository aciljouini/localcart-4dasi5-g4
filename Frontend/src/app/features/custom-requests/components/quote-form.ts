import { Component, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../../core/auth/auth.service';
import { Field } from '../../../shared/ui/field';
import { Action } from '../../../shared/util/async-state';
import { futureDate, integer, isoDate, positive } from '../../../shared/util/validators';
import { QuoteService } from '../services/quote.service';

@Component({
  selector: 'app-quote-form',
  imports: [ReactiveFormsModule, Field],
  template: `
    <form class="space-y-4" [formGroup]="form" (ngSubmit)="submit()">
      <div class="grid gap-4 sm:grid-cols-3">
        <app-field label="Prix" [control]="form.controls.price"><input class="input" type="number" min="0" step="0.01" formControlName="price" /></app-field>
        <app-field label="Délai (jours)" [control]="form.controls.deliveryDays"><input class="input" type="number" min="1" step="1" formControlName="deliveryDays" /></app-field>
        <app-field label="Valable jusqu'au" [control]="form.controls.validUntil"><input class="input" type="date" [min]="tomorrow" formControlName="validUntil" /></app-field>
      </div>
      <app-field label="Message (facultatif)" [control]="form.controls.message"><textarea class="input" rows="3" formControlName="message"></textarea></app-field>
      <div class="flex justify-end"><button type="submit" class="btn btn-primary" [disabled]="action.busy()">Envoyer le devis</button></div>
    </form>
  `,
})
export class QuoteForm {
  private readonly auth = inject(AuthService);
  private readonly quotes = inject(QuoteService);
  readonly requestId = input.required<number>();
  readonly sent = output<void>();

  protected readonly action = new Action();
  protected readonly tomorrow = isoDate(1);
  protected readonly form = inject(NonNullableFormBuilder).group({
    price: [null as number | null, [Validators.required, positive]],
    deliveryDays: [null as number | null, [Validators.required, Validators.min(1), integer]],
    message: ['', Validators.maxLength(2000)],
    validUntil: [isoDate(15), [Validators.required, futureDate]],
  });

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { price, deliveryDays, message, validUntil } = this.form.getRawValue();
    this.action.run(
      this.quotes.create(this.requestId(), this.auth.userId(), {
        price: price!,
        deliveryDays: deliveryDays!,
        message: message.trim() || null,
        validUntil,
      }),
      { success: 'Devis envoyé.', done: () => this.sent.emit() },
    );
  }
}
