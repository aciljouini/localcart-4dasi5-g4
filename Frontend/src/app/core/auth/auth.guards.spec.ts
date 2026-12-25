import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { chatGuard } from './auth.guards';
import { AuthService } from './auth.service';

describe('chatGuard', () => {
  const run = (isLoggedIn: boolean, canChat: boolean) => {
    const login = vi.fn();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { isLoggedIn: () => isLoggedIn, canChat: () => canChat, login } },
      ],
    });
    const result = TestBed.runInInjectionContext(() =>
      chatGuard({} as ActivatedRouteSnapshot, { url: '/chat' } as RouterStateSnapshot),
    );
    return { result, login };
  };

  it('laisse passer un acheteur ou un vendeur', () => {
    expect(run(true, true).result).toBe(true);
  });

  it('redirige un ADMIN vers /dashboard', () => {
    const { result } = run(true, false);
    expect(TestBed.inject(Router).serializeUrl(result as UrlTree)).toBe('/dashboard');
  });

  it('ouvre la connexion pour un visiteur', () => {
    const { result, login } = run(false, false);
    expect(result).toBe(false);
    expect(login).toHaveBeenCalledWith('/chat');
  });
});
