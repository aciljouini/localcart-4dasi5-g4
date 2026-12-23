import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon, IconName } from '../shared/ui/icon';
import { Loader } from '../shared/util/async-state';

@Component({
  selector: 'app-kpi-card',
  imports: [RouterLink, Icon],
  template: `
    <a [routerLink]="link()" class="card card-body flex h-full items-start justify-between gap-4 transition-shadow hover:shadow-lg">
      <div>
        <p class="text-sm text-slate-500">{{ label() }}</p>
        <p class="mt-1 text-3xl font-semibold text-slate-900 tabular-nums">
          @if (loader().loading()) {
            <span class="skeleton inline-block h-8 w-12 rounded bg-slate-200 align-middle"></span>
          } @else {
            {{ loader().error() ? '—' : value() }}
          }
        </p>
        <p class="mt-1 text-xs text-slate-500">{{ loader().error() ? 'Service indisponible' : note() }}</p>
      </div>
      <span class="grid size-10 shrink-0 place-items-center rounded-xl bg-accent-50 text-accent"><app-icon [name]="icon()" [size]="20" /></span>
    </a>
  `,
})
export class KpiCard {
  readonly label = input.required<string>();
  readonly value = input.required<string | number>();
  readonly note = input('');
  readonly icon = input.required<IconName>();
  readonly link = input.required<string | string[]>();
  readonly loader = input.required<Loader<unknown>>();
}
