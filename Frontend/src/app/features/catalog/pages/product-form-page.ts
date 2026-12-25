import { Component, computed, effect, inject, input, untracked } from '@angular/core';
import { FormArray, FormControl, FormGroup, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Action, Loader } from '../../../shared/util/async-state';
import { httpUrl, integer, notBlank, positive } from '../../../shared/util/validators';
import { Category, flattenCategories } from '../models/category.model';
import { Product, ProductRequest } from '../models/product.model';
import { CategoryService } from '../services/category.service';
import { ProductService } from '../services/product.service';

type AttributeGroup = FormGroup<{ key: FormControl<string>; value: FormControl<string> }>;

const asText = (value: unknown): string => (typeof value === 'string' ? value : JSON.stringify(value));

/** Création (/catalog/manage/new) et modification (/catalog/manage/:id/edit). */
@Component({
  selector: 'app-product-form-page',
  imports: [ReactiveFormsModule, RouterLink, Field, Icon, PageHeader, State],
  template: `
    <div class="mx-auto max-w-3xl">
      <app-page-header [heading]="id() ? 'Modifier le produit' : 'Nouveau produit'" backTo="/catalog/manage" [backLabel]="isAdmin ? 'Tous les produits' : 'Mes produits'" />

      @if (id() && !product.data()) {
        <app-state class="card block" [loader]="product" (retry)="load()" />
      } @else if (forbidden()) {
        <p class="card card-body text-sm">Seul le vendeur de ce produit ou un administrateur peut le modifier.</p>
      } @else {
        <form class="space-y-6" [formGroup]="form" (ngSubmit)="submit()">
          <section class="card card-body space-y-4">
            <app-field label="Nom" [control]="form.controls.name"><input class="input" formControlName="name" /></app-field>
            <app-field label="Description" [control]="form.controls.description"><textarea class="input" rows="4" formControlName="description"></textarea></app-field>
            <div class="grid gap-4 sm:grid-cols-3">
              <app-field label="Prix" [control]="form.controls.price"><input class="input" type="number" min="0" step="0.01" formControlName="price" /></app-field>
              <app-field label="Stock" [control]="form.controls.stock"><input class="input" type="number" min="0" step="1" formControlName="stock" /></app-field>
              <app-field label="Catégorie" [control]="form.controls.categoryId" [hint]="categories.error() ?? ''">
                <select class="input" formControlName="categoryId">
                  <option value="" disabled>Choisir</option>
                  @for (node of tree(); track node.id) {
                    <option [value]="node.id">{{ '— '.repeat(node.depth) + node.name }}</option>
                  }
                </select>
              </app-field>
            </div>
          </section>

          <section class="card card-body space-y-4">
            <div class="flex items-center justify-between">
              <h2 class="card-title">Images</h2>
              <button type="button" class="btn btn-secondary btn-sm" (click)="addImage()"><app-icon name="plus" [size]="14" /> Ajouter</button>
            </div>
            @for (control of form.controls.imageUrls.controls; track control) {
              <div class="flex items-start gap-2">
                <app-field class="flex-1" [label]="'Adresse de l’image ' + ($index + 1)" [control]="control">
                  <input class="input" type="url" [formControl]="control" placeholder="https://…" />
                </app-field>
                <button type="button" class="btn btn-ghost mt-6 px-2" [attr.aria-label]="'Retirer l’image ' + ($index + 1)" (click)="form.controls.imageUrls.removeAt($index)"><app-icon name="trash" /></button>
              </div>
            } @empty {
              <p class="text-sm text-slate-500">Aucune image.</p>
            }
          </section>

          <section class="card card-body space-y-4">
            <div class="flex items-center justify-between">
              <h2 class="card-title">Caractéristiques</h2>
              <button type="button" class="btn btn-secondary btn-sm" (click)="addAttribute()"><app-icon name="plus" [size]="14" /> Ajouter</button>
            </div>
            @for (group of form.controls.attributes.controls; track group) {
              <div class="flex items-start gap-2">
                <app-field class="flex-1" label="Nom" [control]="group.controls.key"><input class="input" [formControl]="group.controls.key" placeholder="Couleur" /></app-field>
                <app-field class="flex-1" label="Valeur" [control]="group.controls.value"><input class="input" [formControl]="group.controls.value" placeholder="Bleu" /></app-field>
                <button type="button" class="btn btn-ghost mt-6 px-2" aria-label="Retirer la caractéristique" (click)="form.controls.attributes.removeAt($index)"><app-icon name="trash" /></button>
              </div>
            } @empty {
              <p class="text-sm text-slate-500">Aucune caractéristique.</p>
            }
          </section>

          <div class="flex justify-end gap-2">
            <a class="btn btn-secondary" routerLink="/catalog/manage">Retour</a>
            <button type="submit" class="btn btn-primary" [disabled]="action.busy()">{{ id() ? 'Enregistrer' : 'Mettre en vente' }}</button>
          </div>
        </form>
      }
    </div>
  `,
})
export class ProductFormPage {
  private readonly auth = inject(AuthService);
  private readonly productService = inject(ProductService);
  private readonly categoryService = inject(CategoryService);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  readonly id = input<string>();

  protected readonly isAdmin = this.auth.hasRole('ADMIN');
  protected readonly product = new Loader<Product>();
  protected readonly categories = new Loader<Category[]>();
  protected readonly action = new Action();
  protected readonly tree = computed(() => flattenCategories(this.categories.data() ?? []));
  protected readonly forbidden = computed(() => {
    const p = this.product.data();
    return !!p && !this.isAdmin && p.sellerId !== this.auth.userId();
  });

  protected readonly form = this.fb.group({
    name: ['', notBlank],
    description: [''],
    price: [null as number | null, [Validators.required, positive]],
    stock: [0 as number | null, [Validators.required, Validators.min(0), integer]],
    categoryId: ['', Validators.required],
    imageUrls: new FormArray<FormControl<string>>([]),
    attributes: new FormArray<AttributeGroup>([]),
  });

  constructor() {
    this.categories.run(this.categoryService.list());
    effect(() => {
      if (this.id()) {
        untracked(() => this.load());
      }
    });
  }

  protected load(): void {
    this.product.run(this.productService.getById(this.id()!), (p) => this.fill(p));
  }

  protected addImage(url = ''): void {
    this.form.controls.imageUrls.push(this.fb.control(url, [notBlank, httpUrl]));
  }

  protected addAttribute(key = '', value = ''): void {
    this.form.controls.attributes.push(
      this.fb.group({ key: this.fb.control(key, notBlank), value: this.fb.control(value, notBlank) }),
    );
  }

  private fill(p: Product): void {
    this.form.patchValue({
      name: p.name,
      description: p.description ?? '',
      price: p.price,
      stock: p.stock,
      categoryId: p.categoryId,
    });
    this.form.controls.imageUrls.clear();
    this.form.controls.attributes.clear();
    (p.imageUrls ?? []).forEach((url) => this.addImage(url));
    Object.entries(p.attributes ?? {}).forEach(([key, value]) => this.addAttribute(key, asText(value)));
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    const existing = this.product.data();
    const original = existing?.attributes ?? {};
    const request: ProductRequest = {
      name: value.name.trim(),
      description: value.description.trim() || null,
      price: value.price!,
      categoryId: value.categoryId,
      stock: value.stock!,
      imageUrls: value.imageUrls.map((url) => url.trim()),
      // Une caractéristique non modifiée garde son type d'origine (nombre, booléen...).
      attributes: Object.fromEntries(
        value.attributes.map(({ key, value: text }) => {
          const name = key.trim();
          return [name, name in original && asText(original[name]) === text ? original[name] : text.trim()];
        }),
      ),
    };
    this.action.run(
      existing ? this.productService.update(existing.id, request) : this.productService.create(request),
      {
        success: existing ? 'Produit enregistré.' : 'Produit mis en vente.',
        done: (saved) => void this.router.navigate(['/catalog', saved.id]),
      },
    );
  }
}
