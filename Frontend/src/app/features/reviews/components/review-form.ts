import { Component, computed, effect, inject, input, output, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, of, switchMap } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { ToastService } from '../../../core/toast/toast.service';
import { Field } from '../../../shared/ui/field';
import { Action } from '../../../shared/util/async-state';
import { OrderService } from '../../orders/services/order.service';
import { Review } from '../models/review.model';
import { ReviewService } from '../services/review.service';

/** Création d'un avis, ou modification quand [review] est fourni. */
@Component({
  selector: 'app-review-form',
  imports: [ReactiveFormsModule, Field],
  template: `
    <form class="space-y-4" [formGroup]="form" (ngSubmit)="submit()">
      <app-field label="Note" [control]="form.controls.rating">
        <select class="input max-w-xs" formControlName="rating">
          <option [ngValue]="null" disabled>Choisir une note</option>
          <option [ngValue]="5">5 sur 5, excellent</option>
          <option [ngValue]="4">4 sur 5, très bien</option>
          <option [ngValue]="3">3 sur 5, correct</option>
          <option [ngValue]="2">2 sur 5, décevant</option>
          <option [ngValue]="1">1 sur 5, mauvais</option>
        </select>
      </app-field>
      <app-field label="Commentaire (facultatif)" [control]="form.controls.comment">
        <textarea class="input" rows="3" formControlName="comment"></textarea>
      </app-field>
      <div class="flex justify-end gap-2">
        @if (editing()) {
          <button type="button" class="btn btn-secondary" (click)="cancelled.emit()">Retour</button>
        }
        <button type="submit" class="btn btn-primary" [disabled]="action.busy()">{{ editing() ? 'Enregistrer' : "Publier l'avis" }}</button>
      </div>
    </form>
  `,
})
export class ReviewForm {
  private readonly auth = inject(AuthService);
  private readonly orders = inject(OrderService);
  private readonly reviews = inject(ReviewService);
  private readonly toasts = inject(ToastService);

  readonly productId = input.required<string>();
  readonly review = input<Review | null>(null);
  readonly saved = output<void>();
  readonly cancelled = output<void>();

  protected readonly editing = computed(() => this.review() !== null);
  protected readonly action = new Action();
  protected readonly form = inject(NonNullableFormBuilder).group({
    rating: [null as number | null, Validators.required],
    comment: ['', Validators.maxLength(2000)],
  });

  constructor() {
    effect(() => {
      const review = this.review();
      untracked(() => this.form.reset({ rating: review?.rating ?? null, comment: review?.comment ?? '' }));
    });
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const rating = this.form.controls.rating.value!;
    const comment = this.form.controls.comment.value.trim() || null;
    const existing = this.review();
    const request: Observable<Review | null> = existing
      ? this.reviews.update(existing.id, { customerId: this.auth.userId(), rating, comment })
      : this.create(rating, comment);

    this.action.run(request, {
      errors: {
        403: existing ? "Seul l'auteur peut modifier cet avis." : 'Seuls les clients ayant acheté ce produit peuvent laisser un avis.',
        409: existing ? 'Un avis masqué ne peut plus être modifié.' : 'Vous avez déjà donné votre avis pour cet achat.',
        503: "Le service des commandes est indisponible : impossible de vérifier votre achat pour le moment.",
      },
      done: (review) => {
        if (!review) {
          this.toasts.error('Seuls les clients ayant acheté et payé ce produit peuvent laisser un avis.');
          return;
        }
        this.toasts.success(existing ? 'Avis modifié.' : 'Merci, votre avis est publié.');
        this.form.reset();
        this.saved.emit();
      },
    });
  }

  /** L'avis doit porter l'orderId de l'achat : on le demande d'abord à order-service. */
  private create(rating: number, comment: string | null): Observable<Review | null> {
    const customerId = this.auth.userId();
    const productId = this.productId();
    return this.orders.verifyPurchase(customerId, productId).pipe(
      switchMap((purchase) =>
        purchase.hasPurchased && purchase.orderId != null && purchase.sellerId
          ? this.reviews.create({
              productId,
              customerId,
              sellerId: purchase.sellerId,
              orderId: String(purchase.orderId),
              rating,
              comment,
            })
          : of(null),
      ),
    );
  }
}
