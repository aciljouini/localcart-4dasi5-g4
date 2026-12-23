import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Payment, PaymentRequest } from '../models/payment.model';

/** order-service : PaymentController (/orders/{orderId}/...). */
@Injectable({ providedIn: 'root' })
export class PaymentService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/orders`;

  /** Répond en 2xx même si le paiement est refusé : vérifier status === 'FAILED'. */
  pay(orderId: number, request: PaymentRequest): Observable<Payment> {
    return this.http.post<Payment>(`${this.url}/${orderId}/pay`, request);
  }

  get(orderId: number): Observable<Payment> {
    return this.http.get<Payment>(`${this.url}/${orderId}/payment`);
  }

  refund(orderId: number, reason: string): Observable<void> {
    return this.http.post<void>(`${this.url}/${orderId}/refund`, { reason });
  }
}
