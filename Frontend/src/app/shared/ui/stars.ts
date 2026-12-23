import { Component, computed, input } from '@angular/core';
import { Icon } from './icon';

@Component({
  selector: 'app-stars',
  imports: [Icon],
  template: `
    <span class="inline-flex items-center gap-0.5" role="img" [attr.aria-label]="value() + ' sur 5'">
      @for (star of [1, 2, 3, 4, 5]; track star) {
        <app-icon name="star" [size]="size()" [filled]="star <= rounded()" [class]="star <= rounded() ? 'text-amber-500' : 'text-slate-300'" />
      }
    </span>
  `,
})
export class Stars {
  readonly value = input.required<number>();
  readonly size = input(16);
  protected readonly rounded = computed(() => Math.round(this.value()));
}
