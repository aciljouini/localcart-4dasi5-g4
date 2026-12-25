import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { AuthService } from '../../../core/auth/auth.service';
import { Badge } from '../../../shared/ui/badge';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Icon } from '../../../shared/ui/icon';
import { Stars } from '../../../shared/ui/stars';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { REVIEW_STATUS, RatingSummary, Review } from '../models/review.model';
import { ProductReviewService } from '../services/product-review.service';
import { ReviewService } from '../services/review.service';
import { ReviewForm } from './review-form';

/** Bloc réutilisé par la fiche produit du catalogue : note moyenne, avis, dépôt, réponse, signalement. */
@Component({
  selector: 'app-product-reviews',
  imports: [DatePipe, DecimalPipe, Badge, Icon, Stars, State, UserLink, ReviewForm],
  template: `
    <section class="grid items-start gap-6 lg:grid-cols-3">
      <div class="space-y-6">
        <div class="card card-body">
          <h2 class="card-title">Avis des clients</h2>
          <app-state [loader]="rating" (retry)="load()" />
          @if (rating.data(); as r) {
            <div class="mt-3 flex items-center gap-3">
              <span class="text-3xl font-semibold text-slate-900 tabular-nums">{{ r.average | number: '1.1-2' }}</span>
              <div>
                <app-stars [value]="r.average" />
                <p class="text-xs text-slate-500">{{ r.count }} avis</p>
              </div>
            </div>
            <ul class="mt-4 space-y-2">
              @for (star of [5, 4, 3, 2, 1]; track star) {
                <li class="flex items-center gap-3 text-xs tabular-nums">
                  <span class="w-3 text-right">{{ star }}</span>
                  <span class="h-2 flex-1 overflow-hidden rounded-full bg-slate-100">
                    <span class="block h-full rounded-full bg-amber-500" [style.width.%]="r.count ? ((r.distribution[star] ?? 0) / r.count) * 100 : 0"></span>
                  </span>
                  <span class="w-6 text-right text-slate-500">{{ r.distribution[star] ?? 0 }}</span>
                </li>
              }
            </ul>
          }
        </div>

        @if (canReview()) {
          <div class="card card-body">
            <h2 class="card-title mb-4">Laisser un avis</h2>
            <app-review-form [productId]="productId()" (saved)="load()" />
          </div>
        }
      </div>

      <div class="card lg:col-span-2">
        <app-state [loader]="reviews" [empty]="reviews.data()?.length === 0 ? 'Aucun avis pour ce produit.' : ''" icon="star" (retry)="load()" />
        <ul class="divide-y divide-slate-100">
          @for (review of reviews.data() ?? []; track review.id) {
            <li class="p-5">
              @if (editingId() === review.id) {
                <app-review-form [productId]="productId()" [review]="review" (saved)="onEdited()" (cancelled)="editingId.set(null)" />
              } @else {
                <div class="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
                  <app-stars [value]="review.rating" />
                  @if (auth.isLoggedIn()) {
                    <app-user-link [id]="review.customerId" />
                  } @else {
                    <span class="font-medium">Client vérifié</span>
                  }
                  <span class="text-xs text-slate-500">{{ review.createdAt | date: 'd MMM y' }}</span>
                  @if (showStatus() || review.status === 'REPORTED') {
                    <app-badge [value]="review.status" [map]="statuses" />
                  }
                </div>
                @if (review.comment) {
                  <p class="mt-2 text-sm leading-relaxed break-words whitespace-pre-line">{{ review.comment }}</p>
                }
                @if (review.reply; as reply) {
                  <div class="mt-3 rounded-xl bg-slate-50 p-4 text-sm">
                    <p class="font-medium text-slate-900">
                      Réponse du vendeur <span class="text-xs font-normal text-slate-500">{{ reply.createdAt | date: 'd MMM y' }}</span>
                    </p>
                    <p class="mt-1 break-words whitespace-pre-line">{{ reply.text }}</p>
                  </div>
                }
                @if (auth.isLoggedIn()) {
                  <div class="mt-3 flex flex-wrap gap-1">
                    @if (isAuthor(review)) {
                      <button type="button" class="btn btn-ghost btn-sm" (click)="editingId.set(review.id)"><app-icon name="edit" [size]="14" /> Modifier</button>
                    } @else if (canReport(review)) {
                      <button type="button" class="btn btn-ghost btn-sm" [disabled]="action.busy()" (click)="report(review)"><app-icon name="flag" [size]="14" /> Signaler</button>
                    }
                    @if (canReply(review)) {
                      <button type="button" class="btn btn-ghost btn-sm" [disabled]="action.busy()" (click)="reply(review)"><app-icon name="chat" [size]="14" /> Répondre</button>
                    }
                    @if (isAuthor(review) || auth.hasRole('ADMIN')) {
                      <button type="button" class="btn btn-ghost btn-sm" [disabled]="action.busy()" (click)="remove(review)"><app-icon name="trash" [size]="14" /> Supprimer</button>
                    }
                  </div>
                }
              }
            </li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class ProductReviews {
  protected readonly auth = inject(AuthService);
  private readonly service = inject(ReviewService);
  private readonly productReviews = inject(ProductReviewService);
  private readonly confirm = inject(ConfirmService);

  readonly productId = input.required<string>();
  /** Affiche le statut de chaque avis, et pas seulement celui des avis signalés. */
  readonly showStatus = input(false);

  protected readonly statuses = REVIEW_STATUS;
  protected readonly reviews = new Loader<Review[]>();
  protected readonly rating = new Loader<RatingSummary>();
  protected readonly action = new Action();
  protected readonly editingId = signal<string | null>(null);
  protected readonly canReview = computed(
    () => this.auth.hasRole('BUYER') && !!this.reviews.data() && !this.reviews.data()!.some((r) => this.isAuthor(r)),
  );

  constructor() {
    effect(() => {
      this.productId();
      untracked(() => {
        // Changement de produit : ne pas laisser les avis du précédent à l'écran.
        this.reviews.data.set(null);
        this.rating.data.set(null);
        this.editingId.set(null);
        this.load();
      });
    });
  }

  protected load(): void {
    this.reviews.run(this.productReviews.reviews(this.productId()));
    this.rating.run(this.productReviews.rating(this.productId()));
  }

  protected isAuthor(review: Review): boolean {
    return review.customerId === this.auth.userId();
  }

  /** Un vendeur ne signale que les avis sur ses propres produits ; personne ne signale son propre avis. */
  protected canReport(review: Review): boolean {
    const limitedToOwnProducts = this.auth.hasRole('SELLER') && !this.auth.hasRole('ADMIN');
    return !this.isAuthor(review) && (!limitedToOwnProducts || review.sellerId === this.auth.userId());
  }

  protected canReply(review: Review): boolean {
    return this.auth.hasRole('SELLER') && review.sellerId === this.auth.userId() && !review.reply;
  }

  protected onEdited(): void {
    this.editingId.set(null);
    this.load();
  }

  protected async reply(review: Review): Promise<void> {
    const text = await this.confirm.ask({
      title: "Répondre à l'avis",
      message: 'Une seule réponse est possible par avis. Elle est visible par tous.',
      confirmLabel: 'Publier la réponse',
      prompt: { label: 'Votre réponse', required: true, maxLength: 2000 },
    });
    if (text !== null) {
      this.action.run(this.service.reply(review.id, text), {
        success: 'Réponse publiée.',
        errors: { 409: 'Vous avez déjà répondu à cet avis.' },
        done: () => this.load(),
      });
    }
  }

  protected async report(review: Review): Promise<void> {
    const reason = await this.confirm.ask({
      title: "Signaler l'avis",
      message: 'Un administrateur examinera cet avis.',
      confirmLabel: 'Signaler',
      prompt: { label: 'Motif', required: true, maxLength: 500 },
    });
    if (reason !== null) {
      this.action.run(this.service.report(review.id, reason), {
        success: 'Avis signalé.',
        errors: { 409: 'Vous avez déjà signalé cet avis.' },
        done: () => this.load(),
      });
    }
  }

  protected async remove(review: Review): Promise<void> {
    const answer = await this.confirm.ask({
      title: "Supprimer l'avis",
      message: "L'avis, sa réponse et ses signalements seront définitivement supprimés.",
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.service.delete(review.id), { success: 'Avis supprimé.', done: () => this.load() });
    }
  }
}
