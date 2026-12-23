import { Component, computed, inject, input } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Field } from '../../../shared/ui/field';
import { PageHeader } from '../../../shared/ui/page-header';
import { Stars } from '../../../shared/ui/stars';
import { State } from '../../../shared/ui/state';
import { Loader } from '../../../shared/util/async-state';
import { notBlank } from '../../../shared/util/validators';
import { ProductRef } from '../../catalog/components/product-ref';
import { Product } from '../../catalog/models/product.model';
import { ProductService } from '../../catalog/services/product.service';
import { ProductReviews } from '../components/product-reviews';

/** Le produit choisi vit dans l'URL (?productId=) : la page est partageable. */
@Component({
  selector: 'app-reviews-page',
  imports: [ReactiveFormsModule, Field, PageHeader, ProductRef, ProductReviews, Stars, State],
  template: `
    <app-page-header heading="Avis & Notes" subtitle="Consultez les avis vérifiés d'un produit et donnez le vôtre" />

    <section class="card mb-6">
      <h2 class="card-title px-5 pt-5">Choisir un produit</h2>
      <app-state [loader]="products" [empty]="products.data()?.length === 0 ? 'Aucun produit au catalogue.' : ''" icon="store" (retry)="loadProducts()" />

      @if (products.error()) {
        <form class="flex flex-wrap items-start gap-3 border-t border-slate-100 p-5" (submit)="openTyped($event)">
          <app-field class="w-full max-w-sm" label="Identifiant du produit" [control]="typedId" hint="Le catalogue ne répond pas : saisissez l'identifiant du produit.">
            <input class="input" [formControl]="typedId" />
          </app-field>
          <button type="submit" class="btn btn-primary mt-6">Voir les avis</button>
        </form>
      } @else if (products.data()?.length) {
        <div class="p-5">
          <input class="input max-w-sm" type="search" [formControl]="search" placeholder="Rechercher un produit" aria-label="Rechercher un produit" />
          <ul class="mt-3 grid max-h-56 gap-1 overflow-y-auto sm:grid-cols-2 xl:grid-cols-3">
            @for (product of matches(); track product.id) {
              <li>
                <button
                  type="button"
                  class="tab flex w-full items-center justify-between gap-3 text-left"
                  [class.tab-active]="productId() === product.id"
                  [attr.aria-pressed]="productId() === product.id"
                  (click)="select(product.id)"
                >
                  <span class="min-w-0 truncate">{{ product.name }}</span>
                  <app-stars class="shrink-0" [value]="product.averageRating" [size]="12" />
                </button>
              </li>
            } @empty {
              <li class="px-3 py-2 text-sm text-slate-500">Aucun produit ne correspond à cette recherche.</li>
            }
          </ul>
        </div>
      }
    </section>

    @if (productId(); as id) {
      <h2 class="mb-4 text-lg font-semibold">Avis sur <app-product-ref [id]="id" /></h2>
      <app-product-reviews [productId]="id" [showStatus]="true" />
    } @else {
      <p class="card card-body text-center text-sm text-slate-500">Choisissez un produit pour voir sa note et ses avis.</p>
    }
  `,
})
export class ReviewsPage {
  private readonly productService = inject(ProductService);
  private readonly router = inject(Router);

  /** Paramètre d'URL ?productId= */
  readonly productId = input<string>();

  protected readonly products = new Loader<Product[]>();
  protected readonly search = new FormControl('', { nonNullable: true });
  protected readonly typedId = new FormControl('', { nonNullable: true, validators: notBlank });
  private readonly term = toSignal(this.search.valueChanges, { initialValue: '' });
  /** GET /products ne cherche pas par nom : le filtre se fait ici. */
  protected readonly matches = computed(() => {
    const term = this.term().trim().toLowerCase();
    return (this.products.data() ?? []).filter((p) => p.name.toLowerCase().includes(term));
  });

  constructor() {
    this.loadProducts();
  }

  protected loadProducts(): void {
    this.products.run(this.productService.listAll());
  }

  protected select(productId: string): void {
    void this.router.navigate(['/reviews'], { queryParams: { productId } });
  }

  protected openTyped(event: Event): void {
    event.preventDefault();
    this.typedId.markAsTouched();
    if (this.typedId.valid) {
      this.select(this.typedId.value.trim());
    }
  }
}
