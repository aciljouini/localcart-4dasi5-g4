import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-pager',
  template: `
    @if (totalPages() > 1) {
      <nav class="flex items-center justify-between gap-4 px-5 py-4 text-sm" aria-label="Pagination">
        <button type="button" class="btn btn-secondary btn-sm" [disabled]="page() === 0" (click)="pageChange.emit(page() - 1)">
          Précédent
        </button>
        <span class="text-slate-500 tabular-nums">Page {{ page() + 1 }} sur {{ totalPages() }}</span>
        <button type="button" class="btn btn-secondary btn-sm" [disabled]="page() + 1 >= totalPages()" (click)="pageChange.emit(page() + 1)">
          Suivant
        </button>
      </nav>
    }
  `,
})
export class Pager {
  /** Index de page commençant à 0, comme côté Spring. */
  readonly page = input.required<number>();
  readonly totalPages = input.required<number>();
  readonly pageChange = output<number>();
}
