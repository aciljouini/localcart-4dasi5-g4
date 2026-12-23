import { Component, inject } from '@angular/core';
import { Icon } from '../../shared/ui/icon';
import { ToastService } from './toast.service';

@Component({
  selector: 'app-toast-host',
  imports: [Icon],
  template: `
    <div class="fixed right-4 bottom-4 z-50 flex w-[calc(100%-2rem)] max-w-sm flex-col gap-2" aria-live="polite">
      @for (toast of toasts.toasts(); track toast.id) {
        <div
          class="flex items-start gap-3 rounded-xl border bg-white p-4 text-sm shadow-lg"
          [class]="toast.kind === 'error' ? 'border-red-200' : 'border-primary-100'"
          [attr.role]="toast.kind === 'error' ? 'alert' : 'status'"
        >
          <app-icon
            [name]="toast.kind === 'error' ? 'alert' : 'check'"
            [class]="toast.kind === 'error' ? 'text-red-600' : 'text-primary'"
          />
          <p class="min-w-0 flex-1 break-words text-slate-800">{{ toast.text }}</p>
          <button type="button" class="text-slate-400 hover:text-slate-700" aria-label="Fermer" (click)="toasts.dismiss(toast.id)">
            <app-icon name="x" />
          </button>
        </div>
      }
    </div>
  `,
})
export class ToastHost {
  protected readonly toasts = inject(ToastService);
}
