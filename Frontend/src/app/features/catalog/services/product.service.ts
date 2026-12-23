import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, expand, reduce, shareReplay, tap } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Product, ProductFilter, ProductPage, ProductRequest, StockCheck } from '../models/product.model';

/** catalog-service : ProductController (/products). */
@Injectable({ providedIn: 'root' })
export class ProductService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/products`;
  private readonly cache = new Map<string, Observable<Product>>();

  list(filter: ProductFilter = {}): Observable<ProductPage> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filter)) {
      if (value !== null && value !== undefined && value !== '') {
        params = params.set(key, value);
      }
    }
    return this.http.get<ProductPage>(this.url, { params });
  }

  /** Tous les produits actifs. Le backend n'a pas de filtre par vendeur : il se fait côté front. */
  listAll(): Observable<Product[]> {
    const size = 100;
    return this.list({ page: 0, size }).pipe(
      expand((result) =>
        result.page.number + 1 < result.page.totalPages
          ? this.list({ page: result.page.number + 1, size })
          : EMPTY,
      ),
      reduce((all, result) => [...all, ...result.content], [] as Product[]),
    );
  }

  getById(id: string): Observable<Product> {
    return this.http.get<Product>(`${this.url}/${encodeURIComponent(id)}`);
  }

  /** Pour afficher un nom de produit dans une liste sans répéter le même appel. */
  getCached(id: string): Observable<Product> {
    let product = this.cache.get(id);
    if (!product) {
      product = this.getById(id).pipe(
        tap({ error: () => this.cache.delete(id) }),
        shareReplay(1),
      );
      this.cache.set(id, product);
    }
    return product;
  }

  create(request: ProductRequest): Observable<Product> {
    return this.http.post<Product>(this.url, request);
  }

  update(id: string, request: ProductRequest): Observable<Product> {
    return this.http.put<Product>(`${this.url}/${id}`, request).pipe(tap(() => this.cache.delete(id)));
  }

  /** Désactive le produit : il disparaît du catalogue mais reste en base. */
  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`).pipe(tap(() => this.cache.delete(id)));
  }

  /** 409 si le stock est inférieur à quantity. Réservé à SELLER / ADMIN par la Gateway. */
  checkStock(id: string, quantity: number): Observable<StockCheck> {
    return this.http.post<StockCheck>(`${this.url}/${id}/stock/check`, { quantity });
  }
}
