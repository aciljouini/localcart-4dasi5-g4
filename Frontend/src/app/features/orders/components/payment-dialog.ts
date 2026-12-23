import { Component, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ToastService } from '../../../core/toast/toast.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Field } from '../../../shared/ui/field';
import { Modal } from '../../../shared/ui/modal';
import { Action } from '../../../shared/util/async-state';
import { Order } from '../models/order.model';
import { PAYMENT_METHODS, PaymentMethod, TEST_CARDS } from '../models/payment.model';
import { PaymentService } from '../services/payment.service';

@Component({
  selector: 'app-payment-dialog',
  imports: [ReactiveFormsModule, MoneyPipe, Field, Modal],
  template: `
    <app-modal [open]="true" heading="Payer la commande" (closed)="closed.emit()">
      <form class="space-y-4" [formGroup]="form" (ngSubmit)="submit()">
        <p class="text-sm">
          Montant à régler : <strong class="text-slate-900">{{ order().totalAmount | money }}</strong>
        </p>
        <app-field label="Moyen de paiement" [control]="form.controls.method" hint="Paiement simulé : aucune somme n'est débitée.">
          <select class="input" formControlName="method">
            @for (method of methods; track method) {
              <option [value]="method">{{ labels[method] }}</option>
            }
          </select>
        </app-field>
        @if (form.controls.method.value === 'CREDIT_CARD') {
          <app-field label="Carte de démonstration" [control]="form.controls.cardNumber">
            <select class="input" formControlName="cardNumber">
              @for (card of cards; track card.number) {
                <option [value]="card.number">{{ card.label }}</option>
              }
            </select>
          </app-field>
        }
        <div class="flex justify-end">
          <button type="submit" class="btn btn-primary" [disabled]="action.busy()">Payer</button>
        </div>
      </form>
    </app-modal>
  `,
})
export class PaymentDialog {
  private readonly payments = inject(PaymentService);
  private readonly toasts = inject(ToastService);

  readonly order = input.required<Order>();
  readonly closed = output<void>();
  /** Émis après toute réponse du paiement, acceptée ou refusée. */
  readonly processed = output<void>();

  protected readonly action = new Action();
  protected readonly cards = TEST_CARDS;
  protected readonly labels = PAYMENT_METHODS;
  protected readonly methods = Object.keys(PAYMENT_METHODS) as PaymentMethod[];
  protected readonly form = inject(NonNullableFormBuilder).group({
    method: ['CREDIT_CARD' as PaymentMethod],
    cardNumber: [TEST_CARDS[0].number],
  });

  protected submit(): void {
    const { method, cardNumber } = this.form.getRawValue();
    this.action.run(
      this.payments.pay(this.order().id, { method, cardNumber: method === 'CREDIT_CARD' ? cardNumber : null }),
      {
        done: (payment) => {
          if (payment.status === 'COMPLETED') {
            this.toasts.success('Paiement accepté, commande confirmée.');
          } else if (payment.status === 'FAILED') {
            this.toasts.error(`Paiement refusé : ${payment.failureReason ?? 'motif inconnu'}. Vous pouvez réessayer.`);
          } else {
            this.toasts.success('Paiement en cours de traitement.');
          }
          this.processed.emit();
        },
      },
    );
  }
}
