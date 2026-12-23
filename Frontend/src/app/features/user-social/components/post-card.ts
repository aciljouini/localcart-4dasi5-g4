import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { AuthService } from '../../../core/auth/auth.service';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Icon } from '../../../shared/ui/icon';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { Post } from '../models/post.model';
import { PostService } from '../services/post.service';
import { ShareDialog } from './share-dialog';

@Component({
  selector: 'app-post-card',
  host: { class: 'block' },
  imports: [DatePipe, Icon, UserLink, ShareDialog],
  template: `
    @let p = post();
    <article class="card card-body">
      <header class="flex items-center gap-3 text-sm">
        <span class="grid size-9 place-items-center rounded-full bg-primary-100 text-primary-700"><app-icon name="user" /></span>
        <div class="min-w-0 flex-1">
          <app-user-link [id]="p.authorId" />
          @if (p.originalPostId !== null) {
            <span class="text-slate-500"> a partagé une publication</span>
          }
          <p class="flex items-center gap-1 text-xs text-slate-500">
            {{ p.createdAt | date: 'd MMM y, HH:mm' }}
            <app-icon [name]="p.visibility === 'PUBLIC' ? 'globe' : 'users'" [size]="12" />
            {{ p.visibility === 'PUBLIC' ? 'Public' : 'Abonnés' }}
          </p>
        </div>
        @if (isMine()) {
          <button type="button" class="btn btn-ghost px-2" aria-label="Supprimer la publication" [disabled]="action.busy()" (click)="remove()">
            <app-icon name="trash" />
          </button>
        }
      </header>

      @if (p.content) {
        <p class="mt-4 text-sm leading-relaxed break-words whitespace-pre-line text-slate-800">{{ p.content }}</p>
      }
      @if (p.imageUrl) {
        <img [src]="p.imageUrl" alt="" loading="lazy" class="mt-4 max-h-96 w-full rounded-xl object-cover" />
      }

      @if (p.originalPostId !== null) {
        <div class="mt-4 rounded-xl border border-slate-200 p-4">
          @if (original.data(); as source) {
            <p class="text-sm">
              <app-user-link [id]="source.authorId" />
              <span class="text-xs text-slate-500"> {{ source.createdAt | date: 'd MMM y, HH:mm' }}</span>
            </p>
            <p class="mt-2 text-sm break-words whitespace-pre-line">{{ source.content }}</p>
            @if (source.imageUrl) {
              <img [src]="source.imageUrl" alt="" loading="lazy" class="mt-3 max-h-80 w-full rounded-lg object-cover" />
            }
          } @else {
            <p class="text-sm text-slate-500">{{ original.error() ?? 'Chargement de la publication d’origine…' }}</p>
          }
        </div>
      }

      <footer class="mt-4 flex gap-2 border-t border-slate-100 pt-3">
        <button
          type="button"
          class="btn btn-ghost btn-sm"
          [class.text-red-600]="p.likedByMe"
          [attr.aria-pressed]="p.likedByMe"
          [disabled]="action.busy()"
          (click)="toggleLike()"
        >
          <app-icon name="heart" [size]="16" [filled]="p.likedByMe" />
          <span class="sr-only">J'aime</span> {{ p.likesCount }}
        </button>
        <button type="button" class="btn btn-ghost btn-sm" (click)="sharing.set(true)">
          <app-icon name="share" [size]="16" /> Partager
          @if (p.sharesCount) {
            <span>{{ p.sharesCount }}</span>
          }
        </button>
      </footer>
    </article>

    @if (sharing()) {
      <app-share-dialog [post]="p" (closed)="sharing.set(false)" (shared)="onShared($event)" />
    }
  `,
})
export class PostCard {
  private readonly posts = inject(PostService);
  private readonly auth = inject(AuthService);
  private readonly confirm = inject(ConfirmService);

  readonly post = input.required<Post>();
  readonly changed = output<Post>();
  readonly deleted = output<number>();
  readonly shared = output<Post>();

  protected readonly action = new Action();
  protected readonly sharing = signal(false);
  protected readonly original = new Loader<Post>({
    403: "La publication d'origine est réservée aux abonnés de son auteur.",
    404: "La publication d'origine a été supprimée.",
  });
  protected readonly isMine = computed(() => this.post().authorId === this.auth.userId());
  private readonly originalId = computed(() => this.post().originalPostId);

  constructor() {
    effect(() => {
      const id = this.originalId();
      if (id !== null) {
        untracked(() => this.original.run(this.posts.getById(id)));
      }
    });
  }

  protected toggleLike(): void {
    const post = this.post();
    if (post.likedByMe) {
      this.action.run(this.posts.unlike(post.id), {
        done: () => this.changed.emit({ ...post, likedByMe: false, likesCount: Math.max(0, post.likesCount - 1) }),
      });
    } else {
      this.action.run(this.posts.like(post.id), {
        errors: { 409: 'Vous aimez déjà cette publication.' },
        done: (result) => this.changed.emit({ ...post, likedByMe: true, likesCount: result.likesCount }),
      });
    }
  }

  protected onShared(share: Post): void {
    this.sharing.set(false);
    this.shared.emit(share);
  }

  protected async remove(): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Supprimer la publication',
      message: 'La publication et ses mentions « J’aime » seront définitivement supprimées.',
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.posts.delete(this.post().id), {
        success: 'Publication supprimée.',
        done: () => this.deleted.emit(this.post().id),
      });
    }
  }
}
