import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { CreateReviewRequest, Report, Review, ReviewStatus, SellerReply, UpdateReviewRequest } from '../models/review.model';

/** review-service : ReviewController (/reviews). */
@Injectable({ providedIn: 'root' })
export class ReviewService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/reviews`;

  create(request: CreateReviewRequest): Observable<Review> {
    return this.http.post<Review>(this.url, request);
  }

  list(status: ReviewStatus | null): Observable<Review[]> {
    return this.http.get<Review[]>(this.url, { params: status ? { status } : {} });
  }

  getById(id: string): Observable<Review> {
    return this.http.get<Review>(`${this.url}/${id}`);
  }

  update(id: string, request: UpdateReviewRequest): Observable<Review> {
    return this.http.put<Review>(`${this.url}/${id}`, request);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  reply(id: string, sellerId: string, text: string): Observable<SellerReply> {
    return this.http.post<SellerReply>(`${this.url}/${id}/reply`, { sellerId, text });
  }

  report(id: string, reporterId: string, reason: string): Observable<Report> {
    return this.http.post<Report>(`${this.url}/${id}/report`, { reporterId, reason });
  }

  reports(id: string): Observable<Report[]> {
    return this.http.get<Report[]>(`${this.url}/${id}/reports`);
  }

  /** Réservé au rôle ADMIN par la Gateway. */
  moderate(id: string, status: 'PUBLISHED' | 'HIDDEN'): Observable<Review> {
    return this.http.put<Review>(`${this.url}/${id}/moderate`, { status });
  }
}
