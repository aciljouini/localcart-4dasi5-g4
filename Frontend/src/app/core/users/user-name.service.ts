import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { environment } from '../../../environments/environment';

export interface UserSummary {
  id: string;
  username: string;
  firstName: string | null;
  lastName: string | null;
}

/** user-service refuse plus de 100 identifiants par appel. */
const BATCH_SIZE = 50;
const RETRY_DELAY = 30_000;

const fallback = (id: string): string => `Utilisateur ${id.slice(0, 8)}`;

/**
 * Noms d'utilisateur à partir des identifiants Keycloak (GET /api/users/summary).
 * Les identifiants demandés pendant un même rendu partent dans un seul appel, et chaque nom
 * n'est chargé qu'une fois.
 */
@Injectable({ providedIn: 'root' })
export class UserNameService {
  private readonly http = inject(HttpClient);
  private readonly names = signal<ReadonlyMap<string, string>>(new Map());
  /** Date à partir de laquelle un identifiant sans nom peut être redemandé (Infinity : appel en cours). */
  private readonly retryAt = new Map<string, number>();
  private readonly queue = new Set<string>();

  /**
   * Nom à afficher, à lire dans un template ou un computed : « Utilisateur 1a2b3c4d » d'abord,
   * puis le vrai nom dès qu'il est chargé.
   */
  name(id: string): string {
    const known = this.names().get(id);
    if (known === undefined && id && (this.retryAt.get(id) ?? 0) <= Date.now()) {
      this.retryAt.set(id, Infinity);
      if (!this.queue.size) {
        queueMicrotask(() => this.flush());
      }
      this.queue.add(id);
    }
    return known ?? fallback(id);
  }

  private flush(): void {
    const ids = [...this.queue];
    this.queue.clear();
    for (let i = 0; i < ids.length; i += BATCH_SIZE) {
      this.fetch(ids.slice(i, i + BATCH_SIZE));
    }
  }

  private fetch(ids: string[]): void {
    this.http.get<UserSummary[]>(`${environment.apiUrl}/api/users/summary`, { params: { ids: ids.join(',') } }).subscribe({
      next: (users) => {
        // Keycloak arrêté ou utilisateur inconnu : le backend renvoie le nom de repli, à redemander plus tard.
        const found = users.filter((u) => u.username !== fallback(u.id));
        this.allowRetry(ids);
        if (found.length) {
          this.names.update((names) => new Map([...names, ...found.map((u) => [u.id, u.username] as const)]));
        }
      },
      // Sans conséquence pour l'utilisateur : le nom de repli reste affiché.
      error: (error: unknown) => {
        console.error("Noms d'utilisateur non chargés", error);
        this.allowRetry(ids);
      },
    });
  }

  private allowRetry(ids: string[]): void {
    ids.forEach((id) => this.retryAt.set(id, Date.now() + RETRY_DELAY));
  }
}
