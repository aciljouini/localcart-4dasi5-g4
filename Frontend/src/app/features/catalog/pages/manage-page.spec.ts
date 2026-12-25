import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService, Role } from '../../../core/auth/auth.service';
import { UserNameService } from '../../../core/users/user-name.service';
import { Sidebar } from '../../../layout/sidebar';
import { ChatService } from '../../chat/services/chat.service';
import { newProductGuard } from '../catalog.routes';
import { CategoryService } from '../services/category.service';
import { ProductService } from '../services/product.service';
import { ManagePage } from './manage-page';

const product = (id: string, sellerId: string) => ({ id, sellerId, name: `Produit ${id}`, price: 10, stock: 3, categoryId: 'c1' });

describe('Gestion des produits', () => {
  const render = (role: Role) => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            userId: signal('me'),
            isLoggedIn: signal(true),
            canChat: signal(false),
            hasRole: (r: Role) => r === role,
            hasAnyRole: (roles: Role[]) => roles.includes(role),
          },
        },
        { provide: ChatService, useValue: { unreadTotal: signal(0) } },
        { provide: UserNameService, useValue: { name: (id: string) => `nom de ${id}` } },
        { provide: ProductService, useValue: { listAll: () => of([product('p1', 'me'), product('p2', 'seller-2')]) } },
        { provide: CategoryService, useValue: { list: () => of([]) } },
      ],
    });
    const page = TestBed.createComponent(ManagePage);
    const sidebar = TestBed.createComponent(Sidebar);
    page.detectChanges();
    sidebar.detectChanges();
    const root = page.nativeElement as HTMLElement;
    return {
      root,
      text: root.textContent!,
      entry: (sidebar.nativeElement as HTMLElement).querySelector('a[href="/catalog/manage"]')!.textContent!.trim(),
    };
  };

  it('ADMIN : tous les produits, avec leur vendeur et les actions', () => {
    const { root, text, entry } = render('ADMIN');
    expect(entry).toBe('Gérer les produits');
    expect(root.querySelector('h1')!.textContent).toBe('Gérer les produits');
    expect(text).toContain('Tous les produits de la plateforme');
    expect(text).toContain('Vendeur');
    expect(root.querySelector('a[href="/users/seller-2"]')!.textContent).toBe('nom de seller-2');
    expect(root.querySelector('a[href="/catalog/manage/new"]')).toBeNull();
    expect(root.querySelector('a[href="/catalog/manage/p2/edit"]')).not.toBeNull();
    expect(root.querySelector('[aria-label="Supprimer Produit p2"]')).not.toBeNull();
  });

  it('SELLER : seulement ses produits, sans colonne vendeur', () => {
    const { root, text, entry } = render('SELLER');
    expect(root.querySelector('a[href="/catalog/manage/new"]')).not.toBeNull();
    expect(entry).toBe('Gérer mes produits');
    expect(text).toContain('Vos produits en vente');
    expect(text).toContain('Produit p1');
    expect(text).not.toContain('Produit p2');
    expect(text).not.toContain('Vendeur');
  });

  it('nouveau produit : ouvert au SELLER, un ADMIN revient à la liste', () => {
    const guard = (role: Role) => {
      TestBed.resetTestingModule();
      render(role);
      return TestBed.runInInjectionContext(() => newProductGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));
    };
    expect(guard('SELLER')).toBe(true);
    const target = guard('ADMIN') as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(target)).toBe('/catalog/manage');
  });
});
