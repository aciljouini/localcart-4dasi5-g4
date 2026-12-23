import { Component, computed, effect, inject, input, output, untracked } from '@angular/core';
import { AbstractControl, FormArray, FormControl, NonNullableFormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { AuthService } from '../../../core/auth/auth.service';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { Action } from '../../../shared/util/async-state';
import { futureDate, httpUrl, isoDate, notBlank, positive } from '../../../shared/util/validators';
import { CustomRequest } from '../models/request.model';
import { RequestService } from '../services/request.service';

/** Publication d'une demande, ou modification quand [request] est fourni. */
@Component({
  selector: 'app-request-form',
  imports: [ReactiveFormsModule, Field, Icon],
  template: `
    <form class="space-y-4" [formGroup]="form" (ngSubmit)="submit()">
      <app-field label="Titre" [control]="form.controls.title"><input class="input" formControlName="title" placeholder="Table en olivier sur mesure" /></app-field>
      <app-field label="Description" [control]="form.controls.description" hint="Dimensions, matières, usage : plus c'est précis, meilleurs seront les devis.">
        <textarea class="input" rows="5" formControlName="description"></textarea>
      </app-field>
      <div class="grid gap-4 sm:grid-cols-2">
        <app-field label="Budget (facultatif)" [control]="form.controls.budget"><input class="input" type="number" min="0" step="0.01" formControlName="budget" /></app-field>
        <app-field label="Date souhaitée (facultatif)" [control]="form.controls.desiredDate"><input class="input" type="date" [min]="tomorrow" formControlName="desiredDate" /></app-field>
      </div>
      @if (!request()) {
        <div class="space-y-3">
          <div class="flex items-center justify-between">
            <span class="label mb-0">Pièces jointes (liens)</span>
            <button type="button" class="btn btn-secondary btn-sm" (click)="addAttachment()"><app-icon name="plus" [size]="14" /> Ajouter</button>
          </div>
          @for (control of form.controls.attachmentUrls.controls; track control) {
            <div class="flex items-start gap-2">
              <app-field class="flex-1" [label]="'Lien ' + ($index + 1)" [control]="control"><input class="input" type="url" [formControl]="control" placeholder="https://…" /></app-field>
              <button type="button" class="btn btn-ghost mt-6 px-2" [attr.aria-label]="'Retirer le lien ' + ($index + 1)" (click)="form.controls.attachmentUrls.removeAt($index)"><app-icon name="trash" /></button>
            </div>
          }
        </div>
      }
      <div class="flex justify-end">
        <button type="submit" class="btn btn-primary" [disabled]="action.busy()">{{ request() ? 'Enregistrer' : 'Publier la demande' }}</button>
      </div>
    </form>
  `,
})
export class RequestForm {
  private readonly auth = inject(AuthService);
  private readonly requests = inject(RequestService);
  private readonly fb = inject(NonNullableFormBuilder);

  readonly request = input<CustomRequest | null>(null);
  readonly saved = output<CustomRequest>();

  protected readonly action = new Action();
  protected readonly tomorrow = isoDate(1);
  private readonly initialDate = computed(() => this.request()?.desiredDate ?? '');

  protected readonly form = this.fb.group({
    title: ['', [notBlank, Validators.maxLength(200)]],
    description: ['', notBlank],
    budget: [null as number | null, positive],
    desiredDate: ['', (c: AbstractControl): ValidationErrors | null => (c.value === this.initialDate() ? null : futureDate(c))],
    attachmentUrls: new FormArray<FormControl<string>>([]),
  });

  constructor() {
    effect(() => {
      const r = this.request();
      untracked(() =>
        this.form.patchValue({
          title: r?.title ?? '',
          description: r?.description ?? '',
          budget: r?.budget ?? null,
          desiredDate: r?.desiredDate ?? '',
        }),
      );
    });
  }

  protected addAttachment(): void {
    this.form.controls.attachmentUrls.push(this.fb.control('', [notBlank, httpUrl]));
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    const customerId = this.auth.userId();
    const existing = this.request();
    const common = { title: value.title.trim(), description: value.description.trim(), budget: value.budget };
    const call = existing
      ? this.requests.update(existing.id, customerId, {
          ...common,
          // Date inchangée : non renvoyée, le backend refuserait une date désormais passée.
          desiredDate: value.desiredDate === this.initialDate() ? null : value.desiredDate || null,
        })
      : this.requests.create(customerId, {
          ...common,
          desiredDate: value.desiredDate || null,
          attachmentUrls: value.attachmentUrls.map((url) => url.trim()),
        });
    this.action.run(call, {
      success: existing ? 'Demande modifiée.' : 'Demande publiée.',
      done: (request) => this.saved.emit(request),
    });
  }
}
