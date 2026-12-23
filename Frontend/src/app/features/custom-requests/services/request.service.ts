import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { CreateRequest, CustomRequest, RequestPage, RequestStatus, UpdateRequest } from '../models/request.model';

/** custom-order-service : RequestController (/api/requests). */
@Injectable({ providedIn: 'root' })
export class RequestService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api/requests`;

  list(status: RequestStatus | null, page = 0, size = 20): Observable<RequestPage> {
    return this.http.get<RequestPage>(this.url, {
      params: { page, size, sort: 'createdAt,desc', ...(status ? { status } : {}) },
    });
  }

  listByCustomer(customerId: string): Observable<CustomRequest[]> {
    return this.http.get<CustomRequest[]>(`${this.url}/customer/${customerId}`);
  }

  getById(id: number | string): Observable<CustomRequest> {
    return this.http.get<CustomRequest>(`${this.url}/${id}`);
  }

  create(customerId: string, request: CreateRequest): Observable<CustomRequest> {
    return this.http.post<CustomRequest>(this.url, request, { params: { customerId } });
  }

  update(id: number, customerId: string, request: UpdateRequest): Observable<CustomRequest> {
    return this.http.put<CustomRequest>(`${this.url}/${id}`, request, { params: { customerId } });
  }

  delete(id: number, customerId: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`, { params: { customerId } });
  }

  /** Accepte un devis et refuse automatiquement les autres devis en attente. */
  acceptQuote(id: number, quoteId: number, customerId: string): Observable<CustomRequest> {
    return this.http.post<CustomRequest>(`${this.url}/${id}/accept/${quoteId}`, null, { params: { customerId } });
  }
}
