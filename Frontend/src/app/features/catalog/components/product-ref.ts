import { Component, inject, input } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, map, of, startWith, switchMap } from 'rxjs';
import { ProductService } from '../services/product.service';

/** Affiche le nom d'un produit à partir de son id (paniers, commandes et avis ne stockent que l'id). */
@Component({
  selector: 'app-product-ref',
  imports: [RouterLink],
  template: `
    @if (view(); as v) {
      @if (v.name) {
        <a class="link" [routerLink]="['/catalog', id()]">{{ v.name }}</a>
      } @else {
        <span class="text-slate-500" [title]="id()">{{ v.fallback }}</span>
      }
    }
  `,
})
export class ProductRef {
  private readonly products = inject(ProductService);
  readonly id = input.required<string>();

  protected readonly view = toSignal(
    toObservable(this.id).pipe(
      switchMap((id) =>
        this.products.getCached(id).pipe(
          map((p) => ({ name: p.name, fallback: '' })),
          startWith({ name: '', fallback: 'Chargement…' }),
          catchError((err) =>
            of({ name: '', fallback: err?.status === 404 ? 'Produit retiré du catalogue' : `Produit ${id.slice(-8)}` }),
          ),
        ),
      ),
    ),
  );
}
