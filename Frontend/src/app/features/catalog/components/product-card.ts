import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { Icon } from '../../../shared/ui/icon';
import { Stars } from '../../../shared/ui/stars';
import { Product } from '../models/product.model';

@Component({
  selector: 'app-product-card',
  imports: [RouterLink, MoneyPipe, Icon, Stars],
  template: `
    @let p = product();
    <a [routerLink]="['/catalog', p.id]" class="card group flex h-full flex-col overflow-hidden">
      <span class="grid aspect-4/3 place-items-center overflow-hidden bg-slate-200 text-slate-400">
        @if (image(); as url) {
          <img [src]="url" alt="" loading="lazy" class="size-full object-cover transition-transform group-hover:scale-105" />
        } @else {
          <app-icon name="image" [size]="32" />
        }
      </span>
      <span class="flex flex-1 flex-col gap-1 p-4">
        <span class="line-clamp-2 text-sm font-medium text-slate-900">{{ p.name }}</span>
        @if (p.ratingCount > 0) {
          <span class="flex items-center gap-1.5 text-xs text-slate-500"><app-stars [value]="p.averageRating" [size]="13" /> ({{ p.ratingCount }})</span>
        }
        <span class="mt-auto flex items-end justify-between gap-2 pt-2">
          <span class="font-semibold text-slate-900 tabular-nums">{{ p.price | money }}</span>
          @if (p.stock === 0) {
            <span class="badge bg-slate-100 text-slate-700">Épuisé</span>
          }
        </span>
      </span>
    </a>
  `,
})
export class ProductCard {
  readonly product = input.required<Product>();
  protected readonly image = computed(() => this.product().imageUrls?.[0]);
}
