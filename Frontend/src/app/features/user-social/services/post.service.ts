import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { CreatePostRequest, FeedPage, LikeResult, Post, SharePostRequest } from '../models/post.model';

/** user-service : PostController (/api/posts). */
@Injectable({ providedIn: 'root' })
export class PostService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api/posts`;

  /** size est plafonné à 50 par le backend. */
  feed(cursor: number | null = null, size = 20): Observable<FeedPage> {
    const params: Record<string, number> = cursor === null ? { size } : { size, cursor };
    return this.http.get<FeedPage>(`${this.url}/feed`, { params });
  }

  getById(id: number): Observable<Post> {
    return this.http.get<Post>(`${this.url}/${id}`);
  }

  create(request: CreatePostRequest): Observable<Post> {
    return this.http.post<Post>(this.url, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  like(id: number): Observable<LikeResult> {
    return this.http.post<LikeResult>(`${this.url}/${id}/likes`, null);
  }

  unlike(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}/likes`);
  }

  share(id: number, request: SharePostRequest): Observable<Post> {
    return this.http.post<Post>(`${this.url}/${id}/shares`, request);
  }
}
