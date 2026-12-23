import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { Icon } from '../../../shared/ui/icon';
import { Order } from '../models/order.model';

@Component({
  selector: 'app-order-timeline',
  imports: [DatePipe, Icon],
  template: `
    <ol class="space-y-4">
      @for (step of steps(); track step.label) {
        <li class="flex items-start gap-3 text-sm">
          <span
            class="grid size-7 shrink-0 place-items-center rounded-full"
            [class]="!step.at ? 'bg-slate-100 text-slate-400' : step.failed ? 'bg-red-100 text-red-700' : 'bg-primary text-white'"
          >
            @if (step.at) {
              <app-icon [name]="step.failed ? 'x' : 'check'" [size]="14" />
            }
          </span>
          <div>
            <p [class]="step.at ? 'font-medium text-slate-900' : 'text-slate-500'">{{ step.label }}</p>
            @if (step.at) {
              <p class="text-xs text-slate-500">{{ step.at | date: 'd MMM y, HH:mm' }}</p>
            }
            @if (step.note) {
              <p class="mt-1 text-xs break-words">{{ step.note }}</p>
            }
          </div>
        </li>
      }
    </ol>
  `,
})
export class OrderTimeline {
  readonly order = input.required<Order>();

  protected readonly steps = computed(() => {
    const o = this.order();
    const steps: { label: string; at: string | null; failed?: boolean; note?: string | null }[] = [
      { label: 'Commande créée', at: o.createdAt },
      { label: 'Paiement confirmé', at: o.confirmedAt },
      { label: 'Expédiée', at: o.shippedAt },
      { label: 'Livrée', at: o.deliveredAt },
    ];
    // Une commande annulée n'ira pas plus loin : on ne montre que les étapes atteintes.
    return o.status === 'CANCELLED'
      ? [...steps.filter((s) => s.at), { label: 'Annulée', at: o.cancelledAt, failed: true, note: o.cancellationReason }]
      : steps;
  });
}
