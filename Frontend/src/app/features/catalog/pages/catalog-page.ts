import { Component, computed, effect, inject, input, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { Field } from '../../../shared/ui/field';
import { PageHeader } from '../../../shared/ui/page-header';
import { Pager } from '../../../shared/ui/pager';
import { State } from '../../../shared/ui/state';
import { Loader } from '../../../shared/util/async-state';
import { ProductCard } from '../components/product-card';
import { Category, flattenCategories } from '../models/category.model';
import { ProductPage } from '../models/product.model';
import { CategoryService } from '../services/category.service';
import { ProductService } from '../services/product.service';

const toNumber = (value: string | undefined): number | null =>
  value && Number.isFinite(Number(value)) ? Number(value) : null;

/** Les filtres vivent dans l'URL (?categoryId=&minPrice=&maxPrice=&page=) : la page est partageable. */
@Component({
  selector: 'app-catalog-page',
  imports: [ReactiveFormsModule, Field, PageHeader, Pager, State, ProductCard],
  template: `
    <app-page-header heading="Catalogue" [subtitle]="subtitle()" />
    <div class="grid items-start gap-6 lg:grid-cols-[16rem_1fr]">
      <aside class="space-y-6">
        <section class="card p-3">
          <h2 class="card-title px-2 pt-2 pb-3">Catégories</h2>
          <app-state [loader]="categories" (retry)="loadCategories()" />
          @if (categories.data()) {
            <ul class="max-h-80 overflow-y-auto">
              <li>
                <button type="button" class="tab w-full text-left" [class.tab-active]="!categoryId()" (click)="navigate({ categoryId: null })">Toutes</button>
              </li>
              @for (node of tree(); track node.id) {
                <li [style.padding-left.rem]="node.depth">
                  <button
                    type="button"
                    class="tab w-full text-left"
                    [class.tab-active]="categoryId() === node.id"
                    [attr.aria-pressed]="categoryId() === node.id"
                    (click)="navigate({ categoryId: node.id })"
                  >
                    {{ node.name }}
                  </button>
                </li>
              }
            </ul>
          }
        </section>

        <form class="card card-body space-y-4" [formGroup]="prices" (ngSubmit)="applyPrices()">
          <h2 class="card-title">Prix</h2>
          <div class="grid grid-cols-2 gap-3">
            <app-field label="Minimum" [control]="prices.controls.min"><input class="input" type="number" min="0" step="any" formControlName="min" /></app-field>
            <app-field label="Maximum" [control]="prices.controls.max"><input class="input" type="number" min="0" step="any" formControlName="max" /></app-field>
          </div>
          <button type="submit" class="btn btn-secondary w-full">Appliquer</button>
        </form>
      </aside>

      <section>
        <app-state
          class="card block empty:hidden"
          [loader]="products"
          [empty]="products.data()?.content?.length === 0 ? 'Aucun produit ne correspond à ces filtres.' : ''"
          (retry)="load()"
        >
          @if (hasFilters()) {
            <button type="button" class="btn btn-secondary btn-sm" (click)="navigate({ categoryId: null, minPrice: null, maxPrice: null })">Effacer les filtres</button>
          }
        </app-state>
        @if (products.data(); as result) {
          <div class="grid gap-5 sm:grid-cols-2 xl:grid-cols-3" [class.opacity-60]="products.loading()">
            @for (product of result.content; track product.id) {
              <app-product-card [product]="product" />
            }
          </div>
          <app-pager [page]="result.page.number" [totalPages]="result.page.totalPages" (pageChange)="navigate({ page: $event })" />
        }
      </section>
    </div>
  `,
})
export class CatalogPage {
  private readonly productService = inject(ProductService);
  private readonly categoryService = inject(CategoryService);
  private readonly router = inject(Router);

  readonly categoryId = input<string>();
  readonly minPrice = input<string>();
  readonly maxPrice = input<string>();
  readonly page = input<string>();

  protected readonly products = new Loader<ProductPage>();
  protected readonly categories = new Loader<Category[]>();
  protected readonly tree = computed(() => flattenCategories(this.categories.data() ?? []));
  protected readonly hasFilters = computed(() => !!(this.categoryId() || this.minPrice() || this.maxPrice()));
  protected readonly subtitle = computed(() => {
    const total = this.products.data()?.page.totalElements;
    return total === undefined ? '' : `${total} produit${total > 1 ? 's' : ''}`;
  });
  protected readonly prices = inject(NonNullableFormBuilder).group({
    min: [null as number | null, Validators.min(0)],
    max: [null as number | null, Validators.min(0)],
  });

  constructor() {
    this.loadCategories();
    effect(() => {
      this.prices.setValue({ min: toNumber(this.minPrice()), max: toNumber(this.maxPrice()) });
      this.categoryId();
      this.page();
      untracked(() => this.load());
    });
  }

  protected load(): void {
    this.products.run(
      this.productService.list({
        categoryId: this.categoryId(),
        minPrice: toNumber(this.minPrice()),
        maxPrice: toNumber(this.maxPrice()),
        page: Math.max(0, Math.trunc(toNumber(this.page()) ?? 0)),
        size: 12,
      }),
    );
  }

  protected loadCategories(): void {
    this.categories.run(this.categoryService.list());
  }

  protected applyPrices(): void {
    this.prices.markAllAsTouched();
    if (this.prices.valid) {
      const { min, max } = this.prices.getRawValue();
      this.navigate({ minPrice: min, maxPrice: max });
    }
  }

  /** Changer un filtre ramène à la première page. */
  protected navigate(changes: Record<string, string | number | null>): void {
    void this.router.navigate(['/catalog'], {
      queryParams: { page: null, ...changes },
      queryParamsHandling: 'merge',
    });
  }
}
