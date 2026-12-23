import { Injectable, signal } from '@angular/core';

export interface Toast {
  id: number;
  kind: 'success' | 'error';
  text: string;
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  readonly toasts = signal<Toast[]>([]);

  success(text: string): void {
    this.push('success', text, 4000);
  }

  error(text: string): void {
    this.push('error', text, 8000);
  }

  dismiss(id: number): void {
    this.toasts.update((list) => list.filter((t) => t.id !== id));
  }

  private push(kind: Toast['kind'], text: string, durationMs: number): void {
    const id = this.nextId++;
    // Trois messages au plus, sans doublon.
    this.toasts.update((list) => [...list.filter((t) => t.text !== text), { id, kind, text }].slice(-3));
    setTimeout(() => this.dismiss(id), durationMs);
  }
}
