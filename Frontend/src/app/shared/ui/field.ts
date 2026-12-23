import { Component, computed, input } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { AbstractControl } from '@angular/forms';
import { map, startWith, switchMap } from 'rxjs';

function describe(control: AbstractControl): string {
  const e = control.errors;
  if (!control.touched || !e) return '';
  if (e['required']) return 'Ce champ est obligatoire.';
  if (e['maxlength']) return `${e['maxlength'].requiredLength} caractères maximum.`;
  if (e['min']) return `La valeur minimale est ${e['min'].min}.`;
  if (e['max']) return `La valeur maximale est ${e['max'].max}.`;
  if (e['positive']) return 'La valeur doit être supérieure à 0.';
  if (e['integer']) return 'Saisissez un nombre entier.';
  if (e['future']) return 'La date doit être dans le futur.';
  if (e['pattern']) return 'Saisissez une adresse commençant par http:// ou https://.';
  return 'Valeur invalide.';
}

/** Libellé + champ projeté + message d'erreur. Le <label> englobe le champ : pas besoin d'id. */
@Component({
  selector: 'app-field',
  host: { class: 'block' },
  template: `
    <label class="block">
      <span class="label">{{ label() }}</span>
      <ng-content />
    </label>
    @if (error()) {
      <p class="mt-1 text-xs text-red-700" role="alert">{{ error() }}</p>
    } @else if (hint()) {
      <p class="mt-1 text-xs text-slate-500">{{ hint() }}</p>
    }
  `,
})
export class Field {
  readonly label = input.required<string>();
  readonly control = input.required<AbstractControl>();
  readonly hint = input('');

  private readonly state = toSignal(
    toObservable(this.control).pipe(
      switchMap((c) =>
        c.events.pipe(
          startWith(null),
          map(() => describe(c)),
        ),
      ),
    ),
    { initialValue: '' },
  );
  protected readonly error = computed(() => this.state());
}
