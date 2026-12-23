import { Component, input, output } from '@angular/core';
import { Icon, IconName } from './icon';
import { Loader } from '../util/async-state';

/** États communs d'une lecture : chargement, erreur avec « Réessayer », liste vide. */
@Component({
  selector: 'app-state',
  imports: [Icon],
  template: `
    @if (loader().loading() && !loader().data()) {
      <div class="space-y-3 p-5" role="status" aria-label="Chargement">
        @for (width of ['w-2/3', 'w-full', 'w-1/2']; track width) {
          <div class="skeleton h-4 rounded bg-slate-200" [class]="width"></div>
        }
      </div>
    } @else if (loader().error(); as message) {
      <div class="flex flex-col items-center gap-3 px-6 py-10 text-center" role="alert">
        <app-icon name="alert" class="text-red-600" [size]="24" />
        <p class="max-w-md text-sm text-slate-600">{{ message }}</p>
        <button type="button" class="btn btn-secondary btn-sm" (click)="retry.emit()">Réessayer</button>
      </div>
    } @else if (empty()) {
      <div class="flex flex-col items-center gap-3 px-6 py-10 text-center">
        <app-icon [name]="icon()" class="text-slate-400" [size]="24" />
        <p class="max-w-md text-sm text-slate-500">{{ empty() }}</p>
        <ng-content />
      </div>
    }
  `,
})
export class State {
  readonly loader = input.required<Loader<unknown>>();
  /** Texte de l'état vide ; laisser '' tant que la liste contient des éléments. */
  readonly empty = input<string>('');
  readonly icon = input<IconName>('box');
  readonly retry = output<void>();
}
