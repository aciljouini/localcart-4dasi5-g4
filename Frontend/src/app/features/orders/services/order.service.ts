import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { CreateOrderRequest, Order, PurchaseVerification, UpdateOrderStatusRequest } from '../models/order.model';

/** order-service : OrderController (/orders). */
@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/orders`;

  create(request: CreateOrderRequest): Observable<Order> {
    return this.http.post<Order>(this.url, request);
  }

  getById(id: number | string): Observable<Order> {
    return this.http.get<Order>(`${this.url}/${id}`);
  }

  listByCustomer(customerId: string): Observable<Order[]> {
    return this.http.get<Order[]>(this.url, { params: { customerId } });
  }

  updateStatus(id: number, request: UpdateOrderStatusRequest): Observable<Order> {
    return this.http.put<Order>(`${this.url}/${id}/status`, request);
  }

  cancel(id: number, reason: string): Observable<void> {
    return this.http.post<void>(`${this.url}/${id}/cancel`, reason ? { reason } : {});
  }

  /** Utilisé par l'écran des avis : seul un achat payé permet de noter un produit. */
  verifyPurchase(customerId: string, productId: string): Observable<PurchaseVerification> {
    return this.http.get<PurchaseVerification>(`${this.url}/verify`, { params: { customerId, productId } });
  }
}
