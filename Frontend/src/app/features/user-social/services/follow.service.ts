import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, expand, reduce } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Follower } from '../models/follow.model';

const MAX_PAGE_SIZE = 100;

/** user-service : FollowController (/api/users). */
@Injectable({ providedIn: 'root' })
export class FollowService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api/users`;

  followers(userId: string, page = 0, size = 20): Observable<Follower[]> {
    return this.http.get<Follower[]>(`${this.url}/${encodeURIComponent(userId)}/followers`, { params: { page, size } });
  }

  /** Le backend ne renvoie pas de total : on parcourt les pages jusqu'à la dernière. */
  allFollowers(userId: string): Observable<Follower[]> {
    return this.followers(userId, 0, MAX_PAGE_SIZE).pipe(
      expand((items, index) =>
        items.length < MAX_PAGE_SIZE ? EMPTY : this.followers(userId, index + 1, MAX_PAGE_SIZE),
      ),
      reduce((all, items) => [...all, ...items], [] as Follower[]),
    );
  }

  follow(userId: string): Observable<void> {
    return this.http.post<void>(`${this.url}/${encodeURIComponent(userId)}/follow`, null);
  }

  unfollow(userId: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/${encodeURIComponent(userId)}/follow`);
  }
}
