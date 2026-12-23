import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Courier, CourierRequest } from '../models/courier.model';

/** delivery-service : CourierController (/couriers). */
@Injectable({ providedIn: 'root' })
export class CourierService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/couriers`;

  list(): Observable<Courier[]> {
    return this.http.get<Courier[]>(this.url);
  }

  getById(id: number): Observable<Courier> {
    return this.http.get<Courier>(`${this.url}/${id}`);
  }

  create(request: CourierRequest): Observable<Courier> {
    return this.http.post<Courier>(this.url, request);
  }

  update(id: number, request: CourierRequest): Observable<Courier> {
    return this.http.put<Courier>(`${this.url}/${id}`, request);
  }

  /** PATCH n'est pas encore dans les méthodes CORS autorisées par la Gateway (voir README). */
  setAvailability(id: number, available: boolean): Observable<Courier> {
    return this.http.patch<Courier>(`${this.url}/${id}/availability`, null, { params: { available } });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
