import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal, untracked } from '@angular/core';
import { EMPTY, Observable, Subject, catchError, defer, expand, of, reduce, tap, throwError } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ErrorMessages } from '../../../core/errors/error.service';
import { Follower, Suggestion } from '../models/follow.model';

const MAX_PAGE_SIZE = 100;

export const FOLLOW_ERRORS: ErrorMessages = {
  404: "Cet utilisateur n'existe pas.",
  503: 'Keycloak est indisponible : impossible de vérifier cet utilisateur pour le moment.',
};

/**
 * user-service : FollowController et UserController (/api/users).
 * Garde aussi « est-ce que je suis X ? », partagé par le panneau de suggestions et la page d'un utilisateur.
 */
@Injectable({ providedIn: 'root' })
export class FollowService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/api/users`;
  private readonly states = signal<ReadonlyMap<string, boolean>>(new Map());
  private readonly pending = signal<ReadonlySet<string>>(new Set());

  /** Abonnement créé ou supprimé, une fois confirmé par le serveur : le feed n'a plus le même contenu. */
  readonly changed = new Subject<void>();

  isFollowing(userId: string): boolean {
    return this.states().get(userId) ?? false;
  }

  isPending(userId: string): boolean {
    return this.pending().has(userId);
  }

  /** État lu sur le serveur ; ignoré pendant un clic en cours, dont le résultat sera plus récent. */
  sync(userId: string, following: boolean): void {
    if (!untracked(this.pending).has(userId)) {
      this.setState(userId, following);
    }
  }

  suggestions(limit: number): Observable<Suggestion[]> {
    return this.http.get<Suggestion[]>(`${this.url}/suggestions`, { params: { limit } });
  }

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
    return this.change(userId, true, this.http.post<void>(`${this.url}/${encodeURIComponent(userId)}/follow`, null));
  }

  unfollow(userId: string): Observable<void> {
    return this.change(userId, false, this.http.delete<void>(`${this.url}/${encodeURIComponent(userId)}/follow`));
  }

  /** L'état change dès le clic et revient en arrière si le serveur refuse. */
  private change(userId: string, following: boolean, request: Observable<void>): Observable<void> {
    return defer(() => {
      const before = untracked(() => this.isFollowing(userId));
      this.setState(userId, following);
      this.setPending(userId, true);
      return request.pipe(
        // 409 : déjà abonné (autre onglet). C'est l'état demandé.
        catchError((error: { status?: number }) =>
          following && error.status === 409 ? of(undefined) : throwError(() => error),
        ),
        tap({
          next: () => {
            this.setPending(userId, false);
            this.changed.next();
          },
          error: () => {
            this.setState(userId, before);
            this.setPending(userId, false);
          },
        }),
      );
    });
  }

  private setState(userId: string, following: boolean): void {
    this.states.update((states) => new Map(states).set(userId, following));
  }

  private setPending(userId: string, pending: boolean): void {
    this.pending.update((ids) => new Set(pending ? [...ids, userId] : [...ids].filter((id) => id !== userId)));
  }
}
