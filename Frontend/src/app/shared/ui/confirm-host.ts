import { Component, effect, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { notBlank } from '../util/validators';
import { ConfirmService } from './confirm.service';
import { Field } from './field';
import { Modal } from './modal';

@Component({
  selector: 'app-confirm-host',
  imports: [Modal, Field, ReactiveFormsModule],
  template: `
    <app-modal [open]="!!confirm.request()" [heading]="confirm.request()?.title ?? ''" (closed)="confirm.answer(null)">
      @if (confirm.request(); as request) {
        <form class="space-y-4" (submit)="submit($event)">
          <p class="text-sm">{{ request.message }}</p>
          @if (request.prompt; as prompt) {
            <app-field [label]="prompt.label" [control]="text">
              <textarea class="input" rows="3" [formControl]="text" [attr.maxlength]="prompt.maxLength ?? 255"></textarea>
            </app-field>
          }
          <div class="flex justify-end gap-2">
            <button type="button" class="btn btn-secondary" (click)="confirm.answer(null)">Retour</button>
            <button type="submit" class="btn" [class]="request.danger ? 'btn-danger' : 'btn-primary'">
              {{ request.confirmLabel }}
            </button>
          </div>
        </form>
      }
    </app-modal>
  `,
})
export class ConfirmHost {
  protected readonly confirm = inject(ConfirmService);
  protected readonly text = new FormControl('', { nonNullable: true });

  constructor() {
    effect(() => {
      const request = this.confirm.request();
      this.text.setValidators(request?.prompt?.required ? notBlank : null);
      this.text.reset('');
    });
  }

  protected submit(event: Event): void {
    event.preventDefault();
    this.text.markAsTouched();
    if (this.text.valid) {
      this.confirm.answer(this.text.value.trim());
    }
  }
}
