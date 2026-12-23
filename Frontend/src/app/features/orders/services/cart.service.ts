import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of, throwError } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { AddToCartRequest, Cart } from '../models/cart.model';

/** order-service : CartController (/cart). */
@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/cart`;

  /**
   * Au premier accès, le backend crée le panier dans une transaction en lecture seule, ce que MySQL
   * refuse (500 « Connection is read-only »). Ce cas précis signifie « pas encore de panier ».
   */
  get(customerId: string): Observable<Cart> {
    return this.http.get<Cart>(this.url, { params: { customerId } }).pipe(
      catchError((err: HttpErrorResponse) =>
        err.status === 500 && /read-only/i.test(err.error?.message ?? '')
          ? of<Cart>({ id: null, customerId, items: [], totalAmount: 0, totalItems: 0, createdAt: null, updatedAt: null })
          : throwError(() => err),
      ),
    );
  }

  addItem(request: AddToCartRequest): Observable<Cart> {
    return this.http.post<Cart>(`${this.url}/items`, request);
  }

  removeItem(customerId: string, itemId: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/items/${itemId}`, { params: { customerId } });
  }
}
