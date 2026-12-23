import { Component, inject, signal } from '@angular/core';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Action, Loader } from '../../../shared/util/async-state';
import { PostCard } from '../components/post-card';
import { PostComposer } from '../components/post-composer';
import { FeedPage as FeedResult, Post } from '../models/post.model';
import { PostService } from '../services/post.service';

@Component({
  selector: 'app-feed-page',
  imports: [PageHeader, State, PostCard, PostComposer],
  template: `
    <div class="mx-auto max-w-2xl">
      <app-page-header heading="Feed" subtitle="Vos publications et celles des personnes que vous suivez" />
      <div class="space-y-5">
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
  `,
})
export class FeedPage {
  private readonly service = inject(PostService);
  protected readonly feed = new Loader<FeedResult>();
  protected readonly more = new Action();
  protected readonly posts = signal<Post[]>([]);
  protected readonly nextCursor = signal<number | null>(null);

  constructor() {
    this.load();
  }

  protected load(): void {
    this.feed.run(this.service.feed(), (page) => {
      this.posts.set(page.items);
      this.nextCursor.set(page.nextCursor);
    });
  }

  protected loadMore(): void {
    this.more.run(this.service.feed(this.nextCursor()), {
      done: (page) => {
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
