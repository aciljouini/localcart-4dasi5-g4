import { DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Observable, Subscription } from 'rxjs';
import { ErrorMessages, ErrorService } from '../../core/errors/error.service';
import { ToastService } from '../../core/toast/toast.service';

/** Lecture : données + chargement + message d'erreur, à afficher avec <app-state>. */
export class Loader<T> {
  private readonly errors = inject(ErrorService);
  private readonly destroyRef = inject(DestroyRef);
  private current?: Subscription;

  readonly data = signal<T | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  constructor(private readonly messages: ErrorMessages = {}) {}

  /** Une nouvelle lecture annule la précédente : la réponse affichée est toujours la dernière demandée. */
  run(source: Observable<T>, onData?: (data: T) => void): void {
    this.current?.unsubscribe();
    this.loading.set(true);
    this.error.set(null);
    this.current = source.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (data) => {
        this.data.set(data);
        this.loading.set(false);
        onData?.(data);
      },
      error: (err: unknown) => {
        this.data.set(null);
        this.error.set(this.errors.message(err, this.messages));
        this.loading.set(false);
      },
    });
  }
}

/** Écriture : indicateur busy, toast de succès et toast d'erreur. */
export class Action {
  private readonly errors = inject(ErrorService);
  private readonly toasts = inject(ToastService);
  readonly busy = signal(false);

  run<T>(
    source: Observable<T>,
    options: {
      success?: string;
      errors?: ErrorMessages;
      done?: (value: T) => void;
      failed?: (error: unknown) => void;
    } = {},
  ): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    source.subscribe({
      next: (value) => {
        this.busy.set(false);
        if (options.success) {
          this.toasts.success(options.success);
        }
        options.done?.(value);
      },
      error: (err: unknown) => {
        this.busy.set(false);
        this.errors.notify(err, options.errors);
        options.failed?.(err);
      },
    });
  }
}
