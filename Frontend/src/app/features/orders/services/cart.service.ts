import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { AddToCartRequest, Cart } from '../models/cart.model';

/** order-service : CartController (/cart). */
@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/cart`;

  /** Panier de l'utilisateur connecté, créé par le backend au premier accès. */
  get(): Observable<Cart> {
    return this.http.get<Cart>(this.url);
  }

  addItem(request: AddToCartRequest): Observable<Cart> {
    return this.http.post<Cart>(`${this.url}/items`, request);
  }

  removeItem(itemId: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/items/${itemId}`);
  }
}
