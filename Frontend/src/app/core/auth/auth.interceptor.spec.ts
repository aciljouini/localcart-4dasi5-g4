import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  const auth = { isLoggedIn: vi.fn(), freshToken: vi.fn() };

  beforeEach(() => {
    auth.isLoggedIn.mockReturnValue(true);
    auth.freshToken.mockResolvedValue('jwt');
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  it('ajoute le token aux appels vers la Gateway', async () => {
    http.get(`${environment.apiUrl}/orders`).subscribe();
    await Promise.resolve();
    await Promise.resolve();
    const { request } = backend.expectOne(`${environment.apiUrl}/orders`);
    expect(request.headers.get('Authorization')).toBe('Bearer jwt');
  });

  it("n'envoie jamais le token à un autre domaine", () => {
    for (const url of ['https://exemple.tn/x', `${environment.apiUrl}.exemple.tn/x`]) {
      http.get(url).subscribe();
      expect(backend.expectOne(url).request.headers.has('Authorization')).toBe(false);
    }
  });

  it('laisse passer les lectures publiques sans token', () => {
    auth.isLoggedIn.mockReturnValue(false);
    http.get(`${environment.apiUrl}/products`).subscribe();
    expect(backend.expectOne(`${environment.apiUrl}/products`).request.headers.has('Authorization')).toBe(false);
  });
});
