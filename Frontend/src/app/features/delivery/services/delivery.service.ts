import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import {
  AssignCourierRequest,
  Delivery,
  DeliveryQuote,
  DeliveryQuoteRequest,
  DeliveryRequest,
  StatusUpdateRequest,
  TrackingHistory,
} from '../models/delivery.model';

/** delivery-service : DeliveryController (/deliveries). Voir le README pour la route Gateway manquante. */
@Injectable({ providedIn: 'root' })
export class DeliveryService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/deliveries`;

  create(request: DeliveryRequest): Observable<Delivery> {
    return this.http.post<Delivery>(this.url, request);
  }

  list(): Observable<Delivery[]> {
    return this.http.get<Delivery[]>(this.url);
  }

  getById(id: number | string): Observable<Delivery> {
    return this.http.get<Delivery>(`${this.url}/${id}`);
  }

  listByOrder(orderId: string): Observable<Delivery[]> {
    return this.http.get<Delivery[]>(`${this.url}/order/${encodeURIComponent(orderId)}`);
  }

  listBySeller(sellerId: string): Observable<Delivery[]> {
    return this.http.get<Delivery[]>(`${this.url}/seller`, { params: { sellerId } });
  }

  tracking(id: number | string): Observable<TrackingHistory> {
    return this.http.get<TrackingHistory>(`${this.url}/${id}/tracking`);
  }

  assign(id: number, request: AssignCourierRequest): Observable<Delivery> {
    return this.http.put<Delivery>(`${this.url}/${id}/assign`, request);
  }

  updateStatus(id: number, request: StatusUpdateRequest): Observable<Delivery> {
    return this.http.put<Delivery>(`${this.url}/${id}/status`, request);
  }

  quote(request: DeliveryQuoteRequest): Observable<DeliveryQuote> {
    return this.http.post<DeliveryQuote>(`${this.url}/quote`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
