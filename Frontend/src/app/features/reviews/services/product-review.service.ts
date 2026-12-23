import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { RatingSummary, Review } from '../models/review.model';

/** review-service : ProductReviewController (/products/{id}/...), accessible sans connexion. */
@Injectable({ providedIn: 'root' })
export class ProductReviewService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/products`;

  reviews(productId: string): Observable<Review[]> {
    return this.http.get<Review[]>(`${this.url}/${encodeURIComponent(productId)}/reviews`);
  }

  rating(productId: string): Observable<RatingSummary> {
    return this.http.get<RatingSummary>(`${this.url}/${encodeURIComponent(productId)}/rating`);
  }
}
