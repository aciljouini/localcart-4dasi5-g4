import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { ToastService } from '../../../core/toast/toast.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { Stars } from '../../../shared/ui/stars';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { integer } from '../../../shared/util/validators';
import { ChatService } from '../../chat/services/chat.service';
import { CartService } from '../../orders/services/cart.service';
import { ProductReviews } from '../../reviews/components/product-reviews';
import { Category } from '../models/category.model';
import { Product } from '../models/product.model';
import { CategoryService } from '../services/category.service';
import { ProductService } from '../services/product.service';

@Component({
  selector: 'app-product-detail-page',
  imports: [DecimalPipe, ReactiveFormsModule, RouterLink, MoneyPipe, Field, Icon, PageHeader, Stars, State, UserLink, ProductReviews],
  template: `
    <app-page-header [heading]="product.data()?.name ?? 'Produit'" backTo="/catalog" backLabel="Catalogue">
      @if (canEdit()) {
        <a class="btn btn-secondary" [routerLink]="['/catalog/manage', id(), 'edit']"><app-icon name="edit" [size]="16" /> Modifier</a>
        <button type="button" class="btn btn-danger" [disabled]="action.busy()" (click)="remove()">Supprimer</button>
      }
    </app-page-header>

    <app-state class="card block empty:hidden" [loader]="product" (retry)="load()" />

    @if (product.data(); as p) {
      <div class="mb-8 grid items-start gap-6 lg:grid-cols-2">
        <div class="card overflow-hidden">
          <div class="grid aspect-4/3 place-items-center bg-slate-200 text-slate-400">
            @if (images()[selectedImage()]; as url) {
              <img [src]="url" [alt]="p.name" class="size-full object-contain" />
            } @else {
              <app-icon name="image" [size]="40" />
            }
          </div>
          @if (images().length > 1) {
            <div class="flex gap-2 overflow-x-auto p-3">
              @for (url of images(); track $index) {
                <button
                  type="button"
                  class="size-16 shrink-0 overflow-hidden rounded-lg border-2"
                  [class]="$index === selectedImage() ? 'border-primary' : 'border-transparent'"
                  [attr.aria-label]="'Image ' + ($index + 1)"
                  (click)="selectedImage.set($index)"
                >
                  <img [src]="url" alt="" class="size-full object-cover" />
                </button>
              }
            </div>
          }
        </div>

        <div class="card card-body space-y-5">
          <div class="flex flex-wrap items-center justify-between gap-3">
            <p class="text-3xl font-semibold text-slate-900 tabular-nums">{{ p.price | money }}</p>
            <span class="badge" [class]="p.stock > 0 ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-100 text-slate-700'">
              {{ p.stock > 0 ? p.stock + ' en stock' : 'Épuisé' }}
            </span>
          </div>
          <p class="flex items-center gap-2 text-sm text-slate-500">
            <app-stars [value]="p.averageRating" />
            {{ p.ratingCount ? (p.averageRating | number: '1.0-1') + ' sur 5 (' + p.ratingCount + ' avis)' : 'Pas encore noté' }}
          </p>
          @if (p.description) {
            <p class="text-sm leading-relaxed break-words whitespace-pre-line">{{ p.description }}</p>
          }
          <dl class="divide-y divide-slate-100 border-y border-slate-100 text-sm">
            @if (categoryName()) {
              <div class="flex justify-between gap-4 py-2"><dt class="text-slate-500">Catégorie</dt><dd>{{ categoryName() }}</dd></div>
            }
            @for (attribute of attributes(); track attribute.key) {
              <div class="flex justify-between gap-4 py-2"><dt class="text-slate-500">{{ attribute.key }}</dt><dd class="break-words">{{ attribute.value }}</dd></div>
            }
            @if (auth.isLoggedIn()) {
              <div class="flex justify-between gap-4 py-2"><dt class="text-slate-500">Vendeur</dt><dd><app-user-link [id]="p.sellerId" /></dd></div>
            }
          </dl>

          @if (auth.hasRole('BUYER')) {
            <form class="flex items-start gap-3" (submit)="addToCart($event, p)">
              <app-field class="w-28" label="Quantité" [control]="quantity"><input class="input" type="number" min="1" [formControl]="quantity" /></app-field>
              <button type="submit" class="btn btn-primary mt-6 flex-1" [disabled]="action.busy() || p.stock === 0">
                <app-icon name="cart" [size]="16" /> Ajouter au panier
              </button>
            </form>
            @if (auth.canChat() && p.sellerId !== auth.userId()) {
              <button type="button" class="btn btn-secondary w-full" [disabled]="action.busy()" (click)="contactSeller(p)">
                <app-icon name="chat" [size]="16" /> Contacter le vendeur
              </button>
            }
          } @else if (!auth.isLoggedIn()) {
            <button type="button" class="btn btn-primary w-full" (click)="auth.login('/catalog/' + p.id)">Se connecter pour acheter</button>
          }

          @if (auth.hasAnyRole(['SELLER', 'ADMIN'])) {
            <form class="flex items-start gap-3" (submit)="checkStock($event)">
              <app-field class="w-28" label="Quantité" [control]="stockQuantity"><input class="input" type="number" min="1" [formControl]="stockQuantity" /></app-field>
              <button type="submit" class="btn btn-secondary mt-6" [disabled]="action.busy()">Vérifier le stock</button>
            </form>
          }
        </div>
      </div>

      <app-product-reviews [productId]="p.id" />
    }
  `,
})
export class ProductDetailPage {
  protected readonly auth = inject(AuthService);
  private readonly products = inject(ProductService);
  private readonly categoryService = inject(CategoryService);
  private readonly cart = inject(CartService);
  private readonly chat = inject(ChatService);
  private readonly confirm = inject(ConfirmService);
  private readonly toasts = inject(ToastService);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  protected readonly product = new Loader<Product>({ 404: "Ce produit n'existe pas ou n'est plus en vente." });
  private readonly categories = new Loader<Category[]>();
  protected readonly action = new Action();
  protected readonly selectedImage = signal(0);
  protected readonly quantity = new FormControl<number | null>(1, [Validators.required, Validators.min(1), integer]);
  protected readonly stockQuantity = new FormControl<number | null>(1, [Validators.required, Validators.min(1), integer]);

  protected readonly images = computed(() => this.product.data()?.imageUrls ?? []);
  protected readonly attributes = computed(() =>
    Object.entries(this.product.data()?.attributes ?? {}).map(([key, value]) => ({
      key,
      value: value !== null && typeof value === 'object' ? JSON.stringify(value) : String(value),
    })),
  );
  protected readonly categoryName = computed(
    () => this.categories.data()?.find((c) => c.id === this.product.data()?.categoryId)?.name ?? '',
  );
  protected readonly canEdit = computed(() => {
    const p = this.product.data();
    return !!p && (this.auth.hasRole('ADMIN') || (this.auth.hasRole('SELLER') && p.sellerId === this.auth.userId()));
  });

  constructor() {
    this.categories.run(this.categoryService.list());
    effect(() => {
      this.id();
      untracked(() => {
        this.selectedImage.set(0);
        this.load();
      });
    });
  }

  protected load(): void {
    this.product.run(this.products.getById(this.id()));
  }

  protected addToCart(event: Event, product: Product): void {
    event.preventDefault();
    this.quantity.markAsTouched();
    if (this.quantity.invalid) {
      return;
    }
    this.action.run(
      this.cart.addItem({
        productId: product.id,
        sellerId: product.sellerId,
        quantity: this.quantity.value!,
        unitPrice: product.price,
      }),
      { success: 'Produit ajouté au panier.' },
    );
  }

  protected contactSeller(product: Product): void {
    this.action.run(this.chat.start(product.sellerId), {
      errors: { 404: "Ce vendeur n'est plus joignable." },
      done: (conversation) => void this.router.navigate(['/chat'], { queryParams: { conversation: conversation.id } }),
    });
  }

  protected checkStock(event: Event): void {
    event.preventDefault();
    this.stockQuantity.markAsTouched();
    if (this.stockQuantity.invalid) {
      return;
    }
    const quantity = this.stockQuantity.value!;
    this.action.run(this.products.checkStock(this.id(), quantity), {
      done: () => this.toasts.success(`Stock suffisant pour ${quantity} unité${quantity > 1 ? 's' : ''}.`),
    });
  }

  protected async remove(): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Supprimer le produit',
      message: 'Le produit sera retiré du catalogue. Les commandes existantes ne changent pas.',
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.products.delete(this.id()), {
        success: 'Produit retiré du catalogue.',
        done: () => void this.router.navigate(['/catalog/manage']),
      });
    }
  }
}
