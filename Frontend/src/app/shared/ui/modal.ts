import { Component, ElementRef, effect, input, output, viewChild } from '@angular/core';
import { Icon } from './icon';

/** Fenêtre modale basée sur <dialog> : focus piégé et touche Échap gérés par le navigateur. */
@Component({
  selector: 'app-modal',
  imports: [Icon],
  template: `
    <dialog
      #dialog
      class="w-[calc(100%-2rem)] max-w-lg rounded-2xl bg-white p-0 text-slate-700 shadow-xl"
      [attr.aria-label]="heading()"
      (close)="closed.emit()"
    >
      <div class="flex items-center justify-between gap-4 px-6 pt-5">
        <h2 class="text-lg font-semibold">{{ heading() }}</h2>
        <button type="button" class="text-slate-400 hover:text-slate-700" aria-label="Fermer" (click)="dialog.close()">
          <app-icon name="x" [size]="20" />
        </button>
      </div>
      <div class="px-6 pt-4 pb-6"><ng-content /></div>
    </dialog>
  `,
})
export class Modal {
  readonly open = input.required<boolean>();
  readonly heading = input.required<string>();
  readonly closed = output<void>();
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    effect(() => {
      const el = this.dialog().nativeElement;
      if (this.open() && !el.open) {
        el.showModal();
      } else if (!this.open() && el.open) {
        el.close();
      }
    });
  }
}
