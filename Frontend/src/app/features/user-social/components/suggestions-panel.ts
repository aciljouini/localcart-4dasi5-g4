import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ErrorService } from '../../../core/errors/error.service';
import { State } from '../../../shared/ui/state';
import { Loader } from '../../../shared/util/async-state';
import { Suggestion } from '../models/follow.model';
import { FOLLOW_ERRORS, FollowService } from '../services/follow.service';

const SHOWN = 5;
/** Maximum accepté par le backend. */
const LOADED = 20;

@Component({
  selector: 'app-suggestions-panel',
  host: { class: 'block' },
  imports: [RouterLink, State],
  template: `
    <section class="card" aria-labelledby="suggestions-title">
      <div class="flex items-center justify-between gap-3 px-5 pt-5 pb-2">
        <h2 id="suggestions-title" class="card-title">Suggestions à suivre</h2>
        @if (shown().length) {
          <button type="button" class="link text-sm" [disabled]="loader.loading()" (click)="load()">Voir d'autres</button>
        }
      </div>
      <app-state [loader]="loader" [empty]="loader.data() && !shown().length ? 'Aucune suggestion pour le moment' : ''" icon="users" (retry)="load()" />
      <ul class="divide-y divide-slate-100">
        @for (user of shown(); track user.id) {
          @let following = follows.isFollowing(user.id);
          <li class="flex items-center gap-3 px-5 py-3 text-sm">
            <span class="grid size-9 shrink-0 place-items-center rounded-full bg-primary-100 font-semibold text-primary-700" aria-hidden="true">{{ user.username.charAt(0).toUpperCase() }}</span>
            <div class="min-w-0 flex-1">
              <a class="link block truncate" [routerLink]="['/users', user.id]" [title]="user.username">{{ user.username }}</a>
              <p class="mt-0.5 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-slate-500">
                @for (role of user.roles; track role) {
                  <span class="badge" [class]="role === 'SELLER' ? 'bg-accent-50 text-accent-700' : 'bg-primary-50 text-primary-700'">{{ role === 'SELLER' ? 'Vendeur' : 'Acheteur' }}</span>
                }
                <!-- Les suggestions excluent les personnes déjà suivies : mon abonnement s'ajoute au total reçu. -->
                @let count = user.followersCount + (following ? 1 : 0);
                <span>{{ count }} abonné{{ count > 1 ? 's' : '' }}</span>
              </p>
            </div>
            <button
              type="button"
              class="btn btn-sm group min-w-28 shrink-0"
              [class]="following ? 'btn-secondary' : 'btn-primary'"
              [disabled]="follows.isPending(user.id)"
              [attr.aria-label]="(following ? 'Ne plus suivre ' : 'Suivre ') + user.username"
              (click)="toggle(user)"
            >
              @if (following) {
                <span class="group-hover:hidden group-focus-visible:hidden">Abonné</span>
                <span class="hidden group-hover:inline group-focus-visible:inline">Ne plus suivre</span>
              } @else {
                Suivre
              }
            </button>
          </li>
        }
      </ul>
    </section>
  `,
})
export class SuggestionsPanel {
  protected readonly follows = inject(FollowService);
  private readonly errors = inject(ErrorService);

  protected readonly loader = new Loader<Suggestion[]>();
  protected readonly shown = signal<Suggestion[]>([]);
  private readonly seen = new Set<string>();

  constructor() {
    this.load();
  }

  /**
   * Le backend renvoie toujours les plus suivis d'abord : pour que « Voir d'autres » change la liste,
   * on affiche ceux qui n'ont pas encore été montrés, puis on recommence.
   */
  protected load(): void {
    this.loader.run(this.follows.suggestions(LOADED), (users) => {
      let next = users.filter((u) => !this.seen.has(u.id));
      if (!next.length) {
        this.seen.clear();
        next = users;
      }
      next = next.slice(0, SHOWN);
      next.forEach((u) => {
        this.seen.add(u.id);
        this.follows.sync(u.id, false);
      });
      this.shown.set(next);
    });
  }

  protected toggle(user: Suggestion): void {
    const request = this.follows.isFollowing(user.id) ? this.follows.unfollow(user.id) : this.follows.follow(user.id);
    request.subscribe({ error: (error: unknown) => this.errors.notify(error, FOLLOW_ERRORS) });
  }
}
