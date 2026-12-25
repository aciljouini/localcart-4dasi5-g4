import { DatePipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { Product, ProductPage } from '../features/catalog/models/product.model';
import { ProductRef } from '../features/catalog/components/product-ref';
import { ProductService } from '../features/catalog/services/product.service';
import { ORDER_STATUS, Order } from '../features/orders/models/order.model';
import { OrderService } from '../features/orders/services/order.service';
import { Review } from '../features/reviews/models/review.model';
import { ReviewService } from '../features/reviews/services/review.service';
import { Follower } from '../features/user-social/models/follow.model';
import { FeedPage } from '../features/user-social/models/post.model';
import { FollowService } from '../features/user-social/services/follow.service';
import { PostService } from '../features/user-social/services/post.service';
import { MoneyPipe } from '../shared/pipes/money.pipe';
import { Badge } from '../shared/ui/badge';
import { PageHeader } from '../shared/ui/page-header';
import { Stars } from '../shared/ui/stars';
import { State } from '../shared/ui/state';
import { UserLink } from '../shared/ui/user-link';
import { Loader } from '../shared/util/async-state';
import { KpiCard } from './kpi-card';

const FEED_SIZE = 50;
const LOW_STOCK = 5;

/** Chaque carte charge son propre service : une panne n'empêche pas les autres de s'afficher. */
@Component({
  selector: 'app-dashboard-page',
  imports: [DatePipe, RouterLink, MoneyPipe, Badge, PageHeader, ProductRef, Stars, State, UserLink, KpiCard],
  template: `
    <app-page-header [heading]="'Bonjour ' + auth.username()" subtitle="Votre activité sur LocalCart" />

    <div class="mb-6 grid gap-5 sm:grid-cols-2 xl:grid-cols-4">
      <app-kpi-card label="Mes publications" icon="feed" link="/feed" [loader]="feed" [value]="myPosts()" [note]="feedNote()" />
      <app-kpi-card label="Mes abonnés" icon="users" [link]="['/users', auth.userId()]" [loader]="followers" [value]="followers.data()?.length ?? 0" />
      @if (isBuyer) {
        <app-kpi-card label="Mes commandes" icon="orders" link="/orders" [loader]="orders" [value]="orders.data()?.length ?? 0" [note]="toPay() ? toPay() + ' à payer' : ''" />
      }
      @if (isSeller) {
        <app-kpi-card [label]="isAdmin ? 'Produits de la plateforme' : 'Mes produits'" icon="box" link="/catalog/manage" [loader]="managedProducts" [value]="managedProducts.data()?.length ?? 0" note="en vente" />
      } @else {
        <app-kpi-card label="Produits au catalogue" icon="store" link="/catalog" [loader]="catalog" [value]="catalog.data()?.page?.totalElements ?? 0" />
      }
      @if (isAdmin) {
        <app-kpi-card label="Avis signalés" icon="flag" link="/reviews/moderation" [loader]="reported" [value]="reported.data()?.length ?? 0" note="à modérer" />
      }
    </div>

    <div class="grid items-start gap-6 lg:grid-cols-2">
      @if (isBuyer) {
        <section class="card">
          <div class="flex items-center justify-between px-5 pt-5 pb-2">
            <h2 class="card-title">Commandes récentes</h2>
            <a class="link text-sm" routerLink="/orders">Tout voir</a>
          </div>
          <app-state [loader]="orders" [empty]="orders.data()?.length === 0 ? 'Aucune commande pour le moment.' : ''" icon="orders" (retry)="loadOrders()" />
          <ul class="divide-y divide-slate-100">
            @for (order of recentOrders(); track order.id) {
              <li class="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 px-5 py-3 text-sm">
                <div>
                  <a class="link" [routerLink]="['/orders', order.id]">Commande n° {{ order.id }}</a>
                  <p class="text-xs text-slate-500">{{ order.createdAt | date: 'd MMM y' }}</p>
                </div>
                <span class="ml-auto tabular-nums">{{ order.totalAmount | money }}</span>
                <app-badge [value]="order.status" [map]="orderStatuses" />
              </li>
            }
          </ul>
        </section>
      }

      @if (isSeller) {
        <section class="card">
          <div class="flex items-center justify-between px-5 pt-5 pb-2">
            <h2 class="card-title">Stocks à surveiller</h2>
            <a class="link text-sm" routerLink="/catalog/manage">Gérer</a>
          </div>
          <app-state [loader]="managedProducts" [empty]="managedProducts.data() && !lowStock().length ? 'Aucun produit en stock faible.' : ''" icon="box" (retry)="loadManagedProducts()" />
          <ul class="divide-y divide-slate-100">
            @for (product of lowStock(); track product.id) {
              <li class="flex items-center justify-between gap-4 px-5 py-3 text-sm">
                <a class="link min-w-0 break-words" [routerLink]="['/catalog/manage', product.id, 'edit']">{{ product.name }}</a>
                <span class="badge" [class]="product.stock ? 'bg-amber-100 text-amber-900' : 'bg-red-100 text-red-800'">{{ product.stock ? product.stock + ' restant' + (product.stock > 1 ? 's' : '') : 'Épuisé' }}</span>
              </li>
            }
          </ul>
        </section>
      }

      <section class="card">
        <div class="flex items-center justify-between px-5 pt-5 pb-2">
          <h2 class="card-title">Dernières publications</h2>
          <a class="link text-sm" routerLink="/feed">Ouvrir le feed</a>
        </div>
        <app-state [loader]="feed" [empty]="feed.data()?.items?.length === 0 ? 'Aucune publication à afficher.' : ''" icon="feed" (retry)="loadFeed()" />
        <ul class="divide-y divide-slate-100">
          @for (post of latestPosts(); track post.id) {
            <li class="px-5 py-3 text-sm">
              <p class="flex justify-between gap-4">
                <app-user-link [id]="post.authorId" />
                <span class="text-xs text-slate-500">{{ post.createdAt | date: 'd MMM, HH:mm' }}</span>
              </p>
              <p class="mt-1 line-clamp-2 break-words">{{ post.content || 'A partagé une publication' }}</p>
            </li>
          }
        </ul>
      </section>

      <section class="card">
        <div class="flex items-center justify-between px-5 pt-5 pb-2">
          <h2 class="card-title">Derniers avis</h2>
          <a class="link text-sm" routerLink="/reviews">Avis & Notes</a>
        </div>
        <app-state [loader]="reviews" [empty]="reviews.data()?.length === 0 ? 'Aucun avis pour le moment.' : ''" icon="star" (retry)="loadReviews()" />
        <ul class="divide-y divide-slate-100">
          @for (review of latestReviews(); track review.id) {
            <li class="px-5 py-3 text-sm">
              <p class="flex flex-wrap items-center gap-x-3 gap-y-1">
                <app-stars [value]="review.rating" [size]="14" />
                <app-product-ref [id]="review.productId" />
                <span class="ml-auto text-xs text-slate-500">{{ review.createdAt | date: 'd MMM y' }}</span>
              </p>
              <p class="mt-1 line-clamp-2 break-words">{{ review.comment || 'Sans commentaire' }}</p>
            </li>
          }
        </ul>
      </section>
    </div>
  `,
})
export class DashboardPage {
  protected readonly auth = inject(AuthService);
  private readonly postService = inject(PostService);
  private readonly followService = inject(FollowService);
  private readonly orderService = inject(OrderService);
  private readonly productService = inject(ProductService);
  private readonly reviewService = inject(ReviewService);

  protected readonly orderStatuses = ORDER_STATUS;
  protected readonly isBuyer = this.auth.hasRole('BUYER');
  protected readonly isSeller = this.auth.hasRole('SELLER');
  protected readonly isAdmin = this.auth.hasRole('ADMIN');

  protected readonly feed = new Loader<FeedPage>();
  protected readonly followers = new Loader<Follower[]>();
  protected readonly orders = new Loader<Order[]>();
  /** Ses produits pour un SELLER, tous pour un ADMIN (comme /catalog/manage). */
  protected readonly managedProducts = new Loader<Product[]>();
  protected readonly catalog = new Loader<ProductPage>();
  protected readonly reported = new Loader<Review[]>();
  protected readonly reviews = new Loader<Review[]>();

  /** Aucun endpoint ne compte les publications d'un auteur : on les compte dans la première page du feed. */
  protected readonly myPosts = computed(
    () => this.feed.data()?.items.filter((p) => p.authorId === this.auth.userId()).length ?? 0,
  );
  protected readonly feedNote = computed(() =>
    this.feed.data()?.nextCursor != null ? `parmi les ${FEED_SIZE} dernières du feed` : '',
  );
  protected readonly latestPosts = computed(() => this.feed.data()?.items.slice(0, 5) ?? []);
  /** Le backend trie déjà du plus récent au plus ancien. */
  protected readonly latestReviews = computed(() => this.reviews.data()?.slice(0, 3) ?? []);
  protected readonly recentOrders = computed(() => this.orders.data()?.slice(0, 5) ?? []);
  protected readonly toPay = computed(
    () => this.orders.data()?.filter((o) => o.status === 'PENDING_PAYMENT').length ?? 0,
  );
  protected readonly lowStock = computed(() =>
    (this.managedProducts.data() ?? [])
      .filter((p) => p.stock <= LOW_STOCK)
      .sort((a, b) => a.stock - b.stock)
      .slice(0, 5),
  );

  constructor() {
    this.loadFeed();
    this.loadReviews();
    this.followers.run(this.followService.allFollowers(this.auth.userId()));
    if (this.isBuyer) {
      this.loadOrders();
    }
    if (this.isSeller) {
      this.loadManagedProducts();
    } else {
      this.catalog.run(this.productService.list({ page: 0, size: 1 }));
    }
    if (this.isAdmin) {
      this.reported.run(this.reviewService.list('REPORTED'));
    }
  }

  protected loadFeed(): void {
    this.feed.run(this.postService.feed(null, FEED_SIZE));
  }

  protected loadReviews(): void {
    this.reviews.run(this.reviewService.list('PUBLISHED'));
  }

  protected loadOrders(): void {
    this.orders.run(this.orderService.listMine());
  }

  protected loadManagedProducts(): void {
    this.managedProducts.run(this.productService.listAll(), (all) => {
      if (!this.isAdmin) {
        this.managedProducts.data.set(all.filter((p) => p.sellerId === this.auth.userId()));
      }
    });
  }
}
