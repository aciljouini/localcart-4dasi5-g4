import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Zone, ZoneRequest } from '../models/zone.model';

/** delivery-service : DeliveryZoneController (/zones). */
@Injectable({ providedIn: 'root' })
export class ZoneService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/zones`;

  list(): Observable<Zone[]> {
    return this.http.get<Zone[]>(this.url);
  }

  getById(id: number): Observable<Zone> {
    return this.http.get<Zone>(`${this.url}/${id}`);
  }

  create(request: ZoneRequest): Observable<Zone> {
    return this.http.post<Zone>(this.url, request);
  }

  update(id: number, request: ZoneRequest): Observable<Zone> {
    return this.http.put<Zone>(`${this.url}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
