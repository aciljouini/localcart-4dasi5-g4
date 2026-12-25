import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { AuthService } from '../../../core/auth/auth.service';
import { UserNameService } from '../../../core/users/user-name.service';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { Follower } from '../models/follow.model';
import { FollowService } from '../services/follow.service';

const STEP = 20;

@Component({
  selector: 'app-user-page',
  imports: [DatePipe, Icon, PageHeader, State, UserLink],
  template: `
    <div class="mx-auto max-w-2xl">
      <app-page-header [heading]="isMe() ? auth.username() : names.name(id())" [subtitle]="id()">
        @if (!isMe() && followers.data()) {
          @if (following()) {
            <button type="button" class="btn btn-secondary" [disabled]="action.busy()" (click)="unfollow()">Ne plus suivre</button>
          } @else {
            <button type="button" class="btn btn-primary" [disabled]="action.busy()" (click)="follow()">
              <app-icon name="plus" [size]="16" /> Suivre
            </button>
          }
        }
      </app-page-header>

      <section class="card">
        <h2 class="card-title px-5 pt-5">
          Abonnés
          @if (followers.data(); as list) {
            <span class="font-normal text-slate-500">({{ list.length }})</span>
          }
        </h2>
        <app-state [loader]="followers" [empty]="followers.data()?.length === 0 ? 'Aucun abonné pour le moment.' : ''" icon="users" (retry)="load()" />
        <ul class="divide-y divide-slate-100 pt-2">
          @for (follower of visible(); track follower.userId) {
            <li class="flex items-center justify-between gap-4 px-5 py-3 text-sm">
              <app-user-link [id]="follower.userId" />
              <span class="text-slate-500">depuis le {{ follower.followedAt | date: 'd MMM y' }}</span>
            </li>
          }
        </ul>
        @if ((followers.data()?.length ?? 0) > shown()) {
          <div class="border-t border-slate-100 p-4 text-center">
            <button type="button" class="btn btn-secondary btn-sm" (click)="shown.set(shown() + step)">Afficher plus</button>
          </div>
        }
      </section>
    </div>
  `,
})
export class UserPage {
  protected readonly auth = inject(AuthService);
  protected readonly names = inject(UserNameService);
  private readonly service = inject(FollowService);
  readonly id = input.required<string>();

  protected readonly step = STEP;
  protected readonly shown = signal(STEP);
  protected readonly followers = new Loader<Follower[]>();
  protected readonly action = new Action();
  protected readonly isMe = computed(() => this.id() === this.auth.userId());
  protected readonly visible = computed(() => (this.followers.data() ?? []).slice(0, this.shown()));
  /** Aucun endpoint « est-ce que je suis X ? » : on se cherche dans la liste des abonnés. */
  protected readonly following = computed(
    () => this.followers.data()?.some((f) => f.userId === this.auth.userId()) ?? false,
  );

  constructor() {
    effect(() => {
      this.id();
      untracked(() => {
        this.shown.set(STEP);
        this.followers.data.set(null);
        this.load();
      });
    });
  }

  protected load(): void {
    this.followers.run(this.service.allFollowers(this.id()));
  }

  protected follow(): void {
    this.action.run(this.service.follow(this.id()), {
      success: 'Vous suivez cet utilisateur.',
      errors: {
        404: "Cet utilisateur n'existe pas.",
        409: 'Vous suivez déjà cet utilisateur.',
        503: 'Keycloak est indisponible : impossible de vérifier cet utilisateur pour le moment.',
      },
      done: () => this.load(),
      failed: () => this.load(),
    });
  }

  protected unfollow(): void {
    this.action.run(this.service.unfollow(this.id()), {
      success: 'Vous ne suivez plus cet utilisateur.',
      done: () => this.load(),
    });
  }
}
