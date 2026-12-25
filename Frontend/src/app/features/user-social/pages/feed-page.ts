import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../../core/auth/auth.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Action, Loader } from '../../../shared/util/async-state';
import { PostCard } from '../components/post-card';
import { PostComposer } from '../components/post-composer';
import { SuggestionsPanel } from '../components/suggestions-panel';
import { FeedPage as FeedResult, Post } from '../models/post.model';
import { FollowService } from '../services/follow.service';
import { PostService } from '../services/post.service';

@Component({
  selector: 'app-feed-page',
  imports: [PageHeader, State, PostCard, PostComposer, SuggestionsPanel],
  template: `
    <div class="mx-auto" [class]="showSuggestions ? 'max-w-2xl xl:max-w-5xl' : 'max-w-2xl'">
      <app-page-header heading="Feed" subtitle="Vos publications et celles des personnes que vous suivez" />
      <div class="grid items-start gap-5" [class]="showSuggestions ? 'xl:grid-cols-[minmax(0,1fr)_20rem]' : ''">
        @if (showSuggestions) {
          <app-suggestions-panel class="min-w-0 xl:sticky xl:top-20 xl:order-last" />
        }
        <div class="min-w-0 space-y-5">
          <app-post-composer (created)="prepend($event)" />

          <app-state
            class="block"
            [loader]="feed"
            [empty]="feed.data() && !posts().length ? 'Votre feed est vide. Publiez un premier message ou suivez un vendeur depuis sa page.' : ''"
            icon="feed"
            (retry)="load()"
          />

          @for (post of posts(); track post.id) {
            <app-post-card [post]="post" (changed)="replace($event)" (deleted)="remove($event)" (shared)="onShared($event)" />
          }

          @if (nextCursor() !== null) {
            <div class="text-center">
              <button type="button" class="btn btn-secondary" [disabled]="more.busy()" (click)="loadMore()">Charger plus</button>
            </div>
          }
        </div>
      </div>
    </div>
  `,
})
export class FeedPage {
  private readonly service = inject(PostService);
  private readonly auth = inject(AuthService);
  /** Réservé aux acheteurs et aux vendeurs : masqué pour un ADMIN, même s'il a un autre rôle. */
  protected readonly showSuggestions = this.auth.hasAnyRole(['BUYER', 'SELLER']) && !this.auth.hasRole('ADMIN');
  protected readonly feed = new Loader<FeedResult>();
  protected readonly more = new Action();
  protected readonly posts = signal<Post[]>([]);
  protected readonly nextCursor = signal<number | null>(null);

  constructor() {
    this.load();
    inject(FollowService)
      .changed.pipe(takeUntilDestroyed())
      .subscribe(() => this.load());
  }

  protected load(): void {
    this.feed.run(this.service.feed(), (page) => {
      this.posts.set(page.items);
      this.nextCursor.set(page.nextCursor);
    });
  }

  protected loadMore(): void {
    const cursor = this.nextCursor();
    this.more.run(this.service.feed(cursor), {
      done: (page) => {
        if (this.nextCursor() !== cursor) {
          return; // feed rechargé entre-temps : cette page ne fait plus suite à la liste
        }
        this.posts.update((list) => [...list, ...page.items]);
        this.nextCursor.set(page.nextCursor);
      },
    });
  }

  protected prepend(post: Post): void {
    this.posts.update((list) => [post, ...list]);
  }

  protected replace(post: Post): void {
    this.posts.update((list) => list.map((p) => (p.id === post.id ? post : p)));
  }

  protected remove(id: number): void {
    this.posts.update((list) => list.filter((p) => p.id !== id));
  }

  /** Le backend rattache toujours un partage à la publication d'origine et incrémente son compteur. */
  protected onShared(share: Post): void {
    this.posts.update((list) => [
      share,
      ...list.map((p) => (p.id === share.originalPostId ? { ...p, sharesCount: p.sharesCount + 1 } : p)),
    ]);
  }
}
