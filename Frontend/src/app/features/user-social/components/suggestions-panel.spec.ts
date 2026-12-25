import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../../environments/environment';
import { AuthService, Role } from '../../../core/auth/auth.service';
import { ToastService } from '../../../core/toast/toast.service';
import { Suggestion } from '../models/follow.model';
import { FeedPage } from '../pages/feed-page';
import { UserPage } from '../pages/user-page';
import { SuggestionsPanel } from './suggestions-panel';

const USERS = `${environment.apiUrl}/api/users`;
const FEED = `${environment.apiUrl}/api/posts/feed`;
const suggestion = (id: string, followersCount = 0): Suggestion => ({
  id,
  username: `nom-${id}`,
  firstName: null,
  lastName: null,
  roles: ['SELLER'],
  followersCount,
});

describe('Suggestions à suivre', () => {
  let backend: HttpTestingController;
  let roles: Role[];

  const text = (f: ComponentFixture<unknown>) => (f.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
  const button = (f: ComponentFixture<unknown>, label: string) =>
    [...(f.nativeElement as HTMLElement).querySelectorAll('button')].find(
      (b) => b.getAttribute('aria-label') === label || b.textContent!.trim() === label,
    );
  const answerSuggestions = (list: Suggestion[]) => backend.expectOne((r) => r.url === `${USERS}/suggestions`).flush(list);
  const answerFeed = () => backend.expectOne((r) => r.url === FEED).flush({ items: [], nextCursor: null });

  const panel = (list: Suggestion[]) => {
    const fixture = TestBed.createComponent(SuggestionsPanel);
    fixture.detectChanges();
    answerSuggestions(list);
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => {
    roles = ['BUYER'];
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: {
            userId: signal('me'),
            username: signal('moi'),
            hasRole: (r: Role) => roles.includes(r),
            hasAnyRole: (list: Role[]) => list.some((r) => roles.includes(r)),
          },
        },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
  });

  it('affiche le nom, le rôle, le nombre d’abonnés et un lien vers la page', () => {
    const fixture = panel([suggestion('u1', 3)]);
    expect(text(fixture)).toContain('nom-u1');
    expect(text(fixture)).toContain('Vendeur');
    expect(text(fixture)).toContain('3 abonnés');
    expect(fixture.nativeElement.querySelector('a[href="/users/u1"]')).not.toBeNull();
  });

  it('affiche l’état vide', () => {
    expect(text(panel([]))).toContain('Aucune suggestion pour le moment');
  });

  it('suit puis ne suit plus, sans attendre la réponse', () => {
    const fixture = panel([suggestion('u1')]);
    button(fixture, 'Suivre nom-u1')!.click();
    fixture.detectChanges();
    expect(text(fixture)).toContain('AbonnéNe plus suivre');
    expect(text(fixture)).toContain('1 abonné');
    backend.expectOne({ method: 'POST', url: `${USERS}/u1/follow` }).flush(null);
    fixture.detectChanges();

    button(fixture, 'Ne plus suivre nom-u1')!.click();
    fixture.detectChanges();
    expect(button(fixture, 'Suivre nom-u1')).toBeDefined();
    expect(text(fixture)).toContain('0 abonné');
    backend.expectOne({ method: 'DELETE', url: `${USERS}/u1/follow` }).flush(null);
  });

  it('revient en arrière avec un message si le serveur refuse', () => {
    const fixture = panel([suggestion('u1')]);
    button(fixture, 'Suivre nom-u1')!.click();
    backend.expectOne(`${USERS}/u1/follow`).flush(null, { status: 503, statusText: 'Service Unavailable' });
    fixture.detectChanges();
    expect(button(fixture, 'Suivre nom-u1')!.disabled).toBe(false);
    expect(TestBed.inject(ToastService).toasts()[0].text).toContain('Keycloak est indisponible');
  });

  it('« Voir d’autres » montre les suivants, puis recommence', () => {
    const all = Array.from({ length: 7 }, (_, i) => suggestion(`u${i}`));
    const fixture = panel(all);
    const names = () => [...fixture.nativeElement.querySelectorAll('li a')].map((a: HTMLElement) => a.textContent);
    const more = () => {
      button(fixture, "Voir d'autres")!.click();
      answerSuggestions(all);
      fixture.detectChanges();
    };
    expect(names()).toEqual(['nom-u0', 'nom-u1', 'nom-u2', 'nom-u3', 'nom-u4']);
    more();
    expect(names()).toEqual(['nom-u5', 'nom-u6']);
    more();
    expect(names()).toHaveLength(5);
  });

  it('partage l’abonnement avec la page de l’utilisateur et sa liste d’abonnés', () => {
    const fixture = panel([suggestion('u1')]);
    button(fixture, 'Suivre nom-u1')!.click();
    backend.expectOne(`${USERS}/u1/follow`).flush(null);

    const page = TestBed.createComponent(UserPage);
    page.componentRef.setInput('id', 'u1');
    page.detectChanges();
    const answerFollowers = (ids: string[]) => {
      backend
        .expectOne((r) => r.url === `${USERS}/u1/followers`)
        .flush(ids.map((userId) => ({ userId, followedAt: '2026-01-01T10:00:00Z' })));
      page.detectChanges();
      fixture.detectChanges();
    };
    answerFollowers(['me']);
    expect(text(page)).toContain('Moi');

    button(page, 'Ne plus suivre')!.click();
    backend.expectOne({ method: 'DELETE', url: `${USERS}/u1/follow` }).flush(null);
    answerFollowers([]);
    expect(button(page, 'Suivre')).toBeDefined();
    expect(text(page)).toContain('Aucun abonné');
    expect(button(fixture, 'Suivre nom-u1')).toBeDefined();
  });

  it('recharge le feed après un abonnement', () => {
    const page = TestBed.createComponent(FeedPage);
    page.detectChanges();
    answerFeed();
    answerSuggestions([suggestion('u1')]);
    page.detectChanges();
    button(page, 'Suivre nom-u1')!.click();
    backend.expectNone((r) => r.url === FEED);
    backend.expectOne(`${USERS}/u1/follow`).flush(null);
    answerFeed();
  });

  it('n’apparaît pas pour un ADMIN, même acheteur', () => {
    roles = ['BUYER', 'ADMIN'];
    const page = TestBed.createComponent(FeedPage);
    page.detectChanges();
    answerFeed();
    backend.expectNone((r) => r.url === `${USERS}/suggestions`);
    expect(text(page)).not.toContain('Suggestions à suivre');
  });
});
