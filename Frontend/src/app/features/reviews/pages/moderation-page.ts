import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { Badge } from '../../../shared/ui/badge';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Modal } from '../../../shared/ui/modal';
import { PageHeader } from '../../../shared/ui/page-header';
import { Stars } from '../../../shared/ui/stars';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { ProductRef } from '../../catalog/components/product-ref';
import { REVIEW_STATUS, Report, Review, ReviewStatus } from '../models/review.model';
import { ReviewService } from '../services/review.service';

@Component({
  selector: 'app-moderation-page',
  imports: [DatePipe, Badge, Modal, PageHeader, Stars, State, UserLink, ProductRef],
  template: `
    <app-page-header heading="Modération des avis" subtitle="Un avis signalé reste visible jusqu'à votre décision" />

    <div class="mb-4 flex flex-wrap gap-1" role="group" aria-label="Filtrer par statut">
      @for (tab of tabs; track tab.label) {
        <button type="button" class="tab" [class.tab-active]="filter() === tab.value" [attr.aria-pressed]="filter() === tab.value" (click)="select(tab.value)">
          {{ tab.label }}
        </button>
      }
    </div>

    <section class="card">
      <app-state [loader]="reviews" [empty]="reviews.data()?.length === 0 ? 'Aucun avis dans cette catégorie.' : ''" icon="shield" (retry)="load()" />
      @if (reviews.data()?.length) {
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th>Avis</th><th>Produit</th><th>Auteur</th><th>Statut</th><th class="num">Signalements</th><th><span class="sr-only">Actions</span></th></tr></thead>
            <tbody>
              @for (review of reviews.data(); track review.id) {
                <tr>
                  <td class="min-w-64">
                    <app-stars [value]="review.rating" [size]="14" />
                    <p class="mt-1 line-clamp-2 max-w-md break-words">{{ review.comment || 'Sans commentaire' }}</p>
                    <p class="mt-1 text-xs text-slate-500">{{ review.createdAt | date: 'd MMM y, HH:mm' }}</p>
                  </td>
                  <td><app-product-ref [id]="review.productId" /></td>
                  <td class="whitespace-nowrap"><app-user-link [id]="review.customerId" /></td>
                  <td><app-badge [value]="review.status" [map]="statuses" /></td>
                  <td class="num">{{ review.reportCount }}</td>
                  <td class="text-right"><button type="button" class="btn btn-secondary btn-sm" (click)="open(review)">Examiner</button></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>

    <app-modal [open]="selectedId() !== null" heading="Examiner l'avis" (closed)="selectedId.set(null)">
      <app-state [loader]="detail" (retry)="reloadDetail()" />
      @if (detail.data(); as review) {
        <div class="space-y-4 text-sm">
          <div class="flex items-center gap-3">
            <app-stars [value]="review.rating" /> <app-badge [value]="review.status" [map]="statuses" />
          </div>
          <p class="break-words whitespace-pre-line">{{ review.comment || 'Sans commentaire' }}</p>
          @if (review.reply; as reply) {
            <p class="rounded-xl bg-slate-50 p-3 break-words whitespace-pre-line"><strong>Réponse du vendeur :</strong> {{ reply.text }}</p>
          }
          <div>
            <h3 class="font-semibold">Signalements</h3>
            <app-state [loader]="reports" [empty]="reports.data()?.length === 0 ? 'Aucun signalement.' : ''" icon="flag" (retry)="reloadDetail()" />
            <ul class="mt-2 space-y-2">
              @for (report of reports.data() ?? []; track report.id) {
                <li class="rounded-xl border border-slate-200 p-3">
                  <p class="break-words">{{ report.reason }}</p>
                  <p class="mt-1 text-xs text-slate-500"><app-user-link [id]="report.reporterId" />, {{ report.createdAt | date: 'd MMM y, HH:mm' }}</p>
                </li>
              }
            </ul>
          </div>
          <div class="flex flex-wrap justify-end gap-2 border-t border-slate-100 pt-4">
            <button type="button" class="btn btn-danger" [disabled]="action.busy()" (click)="remove(review)">Supprimer</button>
            @if (review.status !== 'HIDDEN') {
              <button type="button" class="btn btn-secondary" [disabled]="action.busy()" (click)="decide(review, 'HIDDEN')">Masquer</button>
            }
            @if (review.status !== 'PUBLISHED') {
              <button type="button" class="btn btn-primary" [disabled]="action.busy()" (click)="decide(review, 'PUBLISHED')">Publier</button>
            }
          </div>
        </div>
      }
    </app-modal>
  `,
})
export class ModerationPage {
  private readonly service = inject(ReviewService);
  private readonly confirm = inject(ConfirmService);

  protected readonly statuses = REVIEW_STATUS;
  protected readonly tabs: { label: string; value: ReviewStatus | null }[] = [
    { label: 'Signalés', value: 'REPORTED' },
    { label: 'Publiés', value: 'PUBLISHED' },
    { label: 'Masqués', value: 'HIDDEN' },
    { label: 'Tous', value: null },
  ];
  protected readonly filter = signal<ReviewStatus | null>('REPORTED');
  protected readonly reviews = new Loader<Review[]>();
  protected readonly detail = new Loader<Review>();
  protected readonly reports = new Loader<Report[]>();
  protected readonly action = new Action();
  protected readonly selectedId = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected load(): void {
    this.reviews.run(this.service.list(this.filter()));
  }

  protected select(status: ReviewStatus | null): void {
    this.filter.set(status);
    this.load();
  }

  protected open(review: Review): void {
    this.detail.data.set(null);
    this.reports.data.set(null);
    this.selectedId.set(review.id);
    this.reloadDetail();
  }

  protected reloadDetail(): void {
    const id = this.selectedId();
    if (id) {
      this.detail.run(this.service.getById(id));
      this.reports.run(this.service.reports(id));
    }
  }

  protected decide(review: Review, status: 'PUBLISHED' | 'HIDDEN'): void {
    this.action.run(this.service.moderate(review.id, status), {
      success: status === 'HIDDEN' ? 'Avis masqué.' : 'Avis publié.',
      done: () => this.closeAndReload(),
    });
  }

  protected async remove(review: Review): Promise<void> {
    const answer = await this.confirm.ask({
      title: "Supprimer l'avis",
      message: "L'avis, sa réponse et ses signalements seront définitivement supprimés.",
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.service.delete(review.id), {
        success: 'Avis supprimé.',
        done: () => this.closeAndReload(),
      });
    }
  }

  private closeAndReload(): void {
    this.selectedId.set(null);
    this.load();
  }
}
