import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { CreateQuote, MessageSenderType, Quote, QuoteMessage } from '../models/quote.model';

/** custom-order-service : QuoteController (/api). */
@Injectable({ providedIn: 'root' })
export class QuoteService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api`;

  listForRequest(requestId: number | string): Observable<Quote[]> {
    return this.http.get<Quote[]>(`${this.url}/requests/${requestId}/quotes`);
  }

  create(requestId: number, artisanId: string, quote: CreateQuote): Observable<Quote> {
    return this.http.post<Quote>(`${this.url}/requests/${requestId}/quotes`, quote, { params: { artisanId } });
  }

  getById(id: number): Observable<Quote> {
    return this.http.get<Quote>(`${this.url}/quotes/${id}`);
  }

  messages(quoteId: number): Observable<QuoteMessage[]> {
    return this.http.get<QuoteMessage[]>(`${this.url}/quotes/${quoteId}/messages`);
  }

  sendMessage(quoteId: number, senderId: string, senderType: MessageSenderType, content: string): Observable<QuoteMessage> {
    return this.http.post<QuoteMessage>(`${this.url}/quotes/${quoteId}/messages`, { content }, { params: { senderId, senderType } });
  }

  listByArtisan(artisanId: string): Observable<Quote[]> {
    return this.http.get<Quote[]>(`${this.url}/artisan/${artisanId}/quotes`);
  }

  listPendingByArtisan(artisanId: string): Observable<Quote[]> {
    return this.http.get<Quote[]>(`${this.url}/artisan/${artisanId}/quotes/pending`);
  }
}
