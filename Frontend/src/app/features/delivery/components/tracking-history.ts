import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { DELIVERY_STATUS, TrackingEvent } from '../models/delivery.model';

@Component({
  selector: 'app-tracking-history',
  imports: [DatePipe],
  template: `
    <ol class="space-y-5">
      @for (event of events(); track event.id) {
        <li class="flex gap-3 text-sm">
          <span class="mt-1.5 size-2.5 shrink-0 rounded-full" [class]="$last ? 'bg-primary' : 'bg-slate-300'"></span>
          <div class="min-w-0">
            <p class="font-medium text-slate-900">{{ statuses[event.status].label }}</p>
            @if (event.note) {
              <p class="break-words">{{ event.note }}</p>
            }
            <p class="text-xs text-slate-500">{{ event.createdAt | date: 'd MMM y, HH:mm' }}</p>
          </div>
        </li>
      }
    </ol>
  `,
})
export class TrackingHistoryView {
  readonly events = input.required<TrackingEvent[]>();
  protected readonly statuses = DELIVERY_STATUS;
}
