import { Component, computed, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { notBlank } from '../../../shared/util/validators';
import { Category, flattenCategories } from '../models/category.model';
import { Product } from '../models/product.model';
import { CategoryService } from '../services/category.service';
import { ProductService } from '../services/product.service';

@Component({
  selector: 'app-manage-page',
  imports: [ReactiveFormsModule, RouterLink, MoneyPipe, Field, Icon, PageHeader, State, UserLink],
  template: `
    <app-page-header heading="Gérer les produits" [subtitle]="isAdmin ? 'Tous les produits de la plateforme' : 'Vos produits en vente'">
      @if (!isAdmin) {
        <a routerLink="/catalog/manage/new" class="btn btn-primary"><app-icon name="plus" [size]="16" /> Nouveau produit</a>
      }
    </app-page-header>

    <div class="grid items-start gap-6 lg:grid-cols-3">
      <section class="card lg:col-span-2">
        <app-state [loader]="products" [empty]="products.data()?.length === 0 ? 'Aucun produit en vente pour le moment.' : ''" (retry)="load()" />
        @if (products.data()?.length) {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Produit</th>@if (isAdmin) {<th>Vendeur</th>}<th>Catégorie</th><th class="num">Prix</th><th class="num">Stock</th><th><span class="sr-only">Actions</span></th></tr></thead>
              <tbody>
                @for (product of products.data(); track product.id) {
                  <tr>
                    <td><a class="link" [routerLink]="['/catalog', product.id]">{{ product.name }}</a></td>
                    @if (isAdmin) {
                      <td class="whitespace-nowrap"><app-user-link [id]="product.sellerId" /></td>
                    }
                    <td>{{ categoryNames().get(product.categoryId) ?? '—' }}</td>
                    <td class="num">{{ product.price | money }}</td>
                    <td class="num" [class.text-red-700]="product.stock === 0">{{ product.stock }}</td>
                    <td class="text-right whitespace-nowrap">
                      <a class="btn btn-ghost px-2" [routerLink]="['/catalog/manage', product.id, 'edit']" [attr.aria-label]="'Modifier ' + product.name"><app-icon name="edit" /></a>
                      <button type="button" class="btn btn-ghost px-2" [attr.aria-label]="'Supprimer ' + product.name" [disabled]="action.busy()" (click)="remove(product)">
                        <app-icon name="trash" />
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      <aside class="space-y-6">
        <form class="card card-body space-y-4" [formGroup]="categoryForm" (ngSubmit)="createCategory()">
          <h2 class="card-title">Nouvelle catégorie</h2>
          <app-field label="Nom" [control]="categoryForm.controls.name"><input class="input" formControlName="name" /></app-field>
          <app-field label="Catégorie parente" [control]="categoryForm.controls.parentId">
            <select class="input" formControlName="parentId">
              <option value="">Aucune</option>
              @for (node of tree(); track node.id) {
                <option [value]="node.id">{{ '— '.repeat(node.depth) + node.name }}</option>
              }
            </select>
          </app-field>
          <button type="submit" class="btn btn-secondary w-full" [disabled]="categoryAction.busy()">Créer la catégorie</button>
        </form>
        <section class="card card-body">
          <h2 class="card-title mb-3">Catégories existantes</h2>
          <app-state [loader]="categories" [empty]="categories.data()?.length === 0 ? 'Aucune catégorie.' : ''" (retry)="loadCategories()" />
          <ul class="space-y-1 text-sm">
            @for (node of tree(); track node.id) {
              <li [style.padding-left.rem]="node.depth">{{ node.name }}</li>
            }
          </ul>
        </section>
      </aside>
    </div>
  `,
})
export class ManagePage {
  private readonly auth = inject(AuthService);
  private readonly productService = inject(ProductService);
  private readonly categoryService = inject(CategoryService);
  private readonly confirm = inject(ConfirmService);

  protected readonly isAdmin = this.auth.hasRole('ADMIN');
  protected readonly products = new Loader<Product[]>();
  protected readonly categories = new Loader<Category[]>();
  protected readonly action = new Action();
  protected readonly categoryAction = new Action();
  protected readonly tree = computed(() => flattenCategories(this.categories.data() ?? []));
  protected readonly categoryNames = computed(
    () => new Map((this.categories.data() ?? []).map((c) => [c.id, c.name])),
  );
  protected readonly categoryForm = inject(NonNullableFormBuilder).group({
    name: ['', notBlank],
    parentId: [''],
  });

  constructor() {
    this.load();
    this.loadCategories();
  }

  protected load(): void {
    this.products.run(this.productService.listAll(), (all) => {
      if (!this.isAdmin) {
        this.products.data.set(all.filter((p) => p.sellerId === this.auth.userId()));
      }
    });
  }

  protected loadCategories(): void {
    this.categories.run(this.categoryService.list());
  }

  protected createCategory(): void {
    this.categoryForm.markAllAsTouched();
    if (this.categoryForm.invalid) {
      return;
    }
    const { name, parentId } = this.categoryForm.getRawValue();
    this.categoryAction.run(this.categoryService.create({ name: name.trim(), parentId: parentId || null }), {
      success: 'Catégorie créée.',
      errors: { 409: 'Une catégorie porte déjà ce nom.' },
      done: () => {
        this.categoryForm.reset();
        this.loadCategories();
      },
    });
  }

  protected async remove(product: Product): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Supprimer le produit',
      message: `« ${product.name} » sera retiré du catalogue. Les commandes existantes ne changent pas.`,
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.productService.delete(product.id), {
        success: 'Produit retiré du catalogue.',
        done: () => this.load(),
      });
    }
  }
}
