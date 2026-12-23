import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ErrorService } from './error.service';

const http = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

describe('ErrorService', () => {
  let service: ErrorService;
  beforeEach(() => (service = TestBed.inject(ErrorService)));

  it('donne un message distinct pour chaque statut attendu', () => {
    const messages = [400, 401, 403, 404, 409, 503].map((s) => service.message(http(s)));
    expect(new Set(messages).size).toBe(6);
  });

  it("lit le format d'erreur de chaque microservice", () => {
    const bodies: [string, unknown, string][] = [
      ['user', { title: 'Conflict', detail: 'Already following this user' }, 'Already following this user'],
      ['catalog', { error: 'Conflict', message: 'Stock insuffisant' }, 'Stock insuffisant'],
      ['review', { error: 'Duplicate entry' }, 'Duplicate entry'],
      ['order', { message: 'Erreur', validationErrors: { quantity: 'minimum 1' } }, 'minimum 1'],
      ['custom-order', { message: 'Erreur', errors: { price: 'prix positif' } }, 'prix positif'],
    ];
    for (const [, body, expected] of bodies) {
      expect(service.message(http(409, body))).toContain(expected);
    }
  });

  it("n'affiche pas le corps d'erreur par défaut de Spring", () => {
    expect(service.message(http(404, { error: 'Not Found', path: '/api/x' }))).toBe('Élément introuvable.');
  });

  it("privilégie le message de l'écran", () => {
    expect(service.message(http(409), { 409: 'Déjà aimé' })).toBe('Déjà aimé');
  });
});
