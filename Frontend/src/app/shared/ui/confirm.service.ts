import { Injectable, signal } from '@angular/core';

export interface ConfirmOptions {
  title: string;
  message: string;
  confirmLabel: string;
  danger?: boolean;
  /** Affiche un champ texte (motif, note...). */
  prompt?: { label: string; required?: boolean; maxLength?: number };
}

export interface ConfirmRequest extends ConfirmOptions {
  resolve: (answer: string | null) => void;
}

@Injectable({ providedIn: 'root' })
export class ConfirmService {
  readonly request = signal<ConfirmRequest | null>(null);

  /** Résout avec le texte saisi ('' sans prompt), ou null si l'utilisateur annule. */
  ask(options: ConfirmOptions): Promise<string | null> {
    return new Promise((resolve) => this.request.set({ ...options, resolve }));
  }

  answer(value: string | null): void {
    const current = this.request();
    this.request.set(null);
    current?.resolve(value);
  }
}
