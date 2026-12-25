import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { UserNameService } from './user-name.service';

const user = (id: string, username: string) => ({ id, username, firstName: null, lastName: null });

describe('UserNameService', () => {
  let service: UserNameService;
  let backend: HttpTestingController;

  const request = () => backend.expectOne((r) => r.url === `${environment.apiUrl}/api/users/summary`);
  const tick = () => vi.advanceTimersByTimeAsync(0);

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(UserNameService);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    backend.verify();
    vi.useRealTimers();
  });

  it('regroupe les identifiants en un appel, puis garde les noms', async () => {
    expect(service.name('11111111-aaaa')).toBe('Utilisateur 11111111');
    service.name('22222222-bbbb');
    service.name('11111111-aaaa');
    await tick();
    const call = request();
    expect(call.request.params.get('ids')).toBe('11111111-aaaa,22222222-bbbb');
    service.name('11111111-aaaa');
    await tick();
    call.flush([user('11111111-aaaa', 'lea'), user('22222222-bbbb', 'sami')]);

    expect(service.name('11111111-aaaa')).toBe('lea');
    expect(service.name('22222222-bbbb')).toBe('sami');
    await vi.advanceTimersByTimeAsync(60_000);
    service.name('11111111-aaaa');
    await tick();
  });

  it('découpe les longues listes', async () => {
    for (let i = 0; i < 60; i++) {
      service.name(`u${i}`);
    }
    await tick();
    const calls = backend.match(() => true);
    expect(calls.map((c) => c.request.params.get('ids')!.split(',').length)).toEqual([50, 10]);
  });

  it('garde le nom de repli en cas d’échec et ne réessaie qu’après un délai', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
    service.name('11111111-aaaa');
    await tick();
    request().flush(null, { status: 503, statusText: 'Service Unavailable' });
    expect(service.name('11111111-aaaa')).toBe('Utilisateur 11111111');
    await tick();
    backend.expectNone(() => true);

    // Keycloak arrêté : user-service répond 200 avec le nom de repli.
    await vi.advanceTimersByTimeAsync(30_000);
    service.name('11111111-aaaa');
    await tick();
    request().flush([user('11111111-aaaa', 'Utilisateur 11111111')]);

    await vi.advanceTimersByTimeAsync(30_000);
    service.name('11111111-aaaa');
    await tick();
    request().flush([user('11111111-aaaa', 'lea')]);
    expect(service.name('11111111-aaaa')).toBe('lea');
  });
});
