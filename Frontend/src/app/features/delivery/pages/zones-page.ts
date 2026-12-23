import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Action, Loader } from '../../../shared/util/async-state';
import { notBlank, positive } from '../../../shared/util/validators';
import { DeliveryTabs } from '../components/delivery-tabs';
import { Zone } from '../models/zone.model';
import { ZoneService } from '../services/zone.service';

@Component({
  selector: 'app-zones-page',
  imports: [ReactiveFormsModule, MoneyPipe, Field, Icon, PageHeader, State, DeliveryTabs],
  template: `
    <app-page-header heading="Zones de livraison" />
    <app-delivery-tabs />
    <div class="grid items-start gap-6 lg:grid-cols-3">
      <section class="card lg:col-span-2">
        <app-state [loader]="zones" [empty]="zones.data()?.length === 0 ? 'Aucune zone de livraison.' : ''" icon="pin" (retry)="load()" />
        @if (zones.data()?.length) {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Zone</th><th class="num">Frais par colis</th><th><span class="sr-only">Actions</span></th></tr></thead>
              <tbody>
                @for (zone of zones.data(); track zone.id) {
                  <tr>
                    <td class="font-medium text-slate-900">{{ zone.name }}</td>
                    <td class="num">{{ zone.fee | money }}</td>
                    <td class="text-right whitespace-nowrap">
                      <button type="button" class="btn btn-ghost px-2" [attr.aria-label]="'Modifier ' + zone.name" [disabled]="action.busy()" (click)="edit(zone)"><app-icon name="edit" /></button>
                      <button type="button" class="btn btn-ghost px-2" [attr.aria-label]="'Supprimer ' + zone.name" [disabled]="action.busy()" (click)="remove(zone)"><app-icon name="trash" /></button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      <form class="card card-body space-y-4" [formGroup]="form" (ngSubmit)="submit()">
        <h2 class="card-title">{{ editingId() === null ? 'Nouvelle zone' : 'Modifier la zone' }}</h2>
        <app-field label="Nom" [control]="form.controls.name" hint="Utilisez le nom de la ville : l'estimation des frais cherche la zone par ville."><input class="input" formControlName="name" /></app-field>
        <app-field label="Frais par colis" [control]="form.controls.fee"><input class="input" type="number" min="0" step="0.01" formControlName="fee" /></app-field>
        <div class="flex justify-end gap-2">
          @if (editingId() !== null) {
            <button type="button" class="btn btn-secondary" (click)="reset()">Retour</button>
          }
          <button type="submit" class="btn btn-primary" [disabled]="action.busy()">{{ editingId() === null ? 'Ajouter' : 'Enregistrer' }}</button>
        </div>
      </form>
    </div>
  `,
})
export class ZonesPage {
  private readonly service = inject(ZoneService);
  private readonly confirm = inject(ConfirmService);

  protected readonly zones = new Loader<Zone[]>();
  protected readonly action = new Action();
  protected readonly editingId = signal<number | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', notBlank],
    fee: [null as number | null, [Validators.required, positive]],
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.zones.run(this.service.list());
  }

  protected reset(): void {
    this.editingId.set(null);
    this.form.reset();
  }

  protected edit(zone: Zone): void {
    this.action.run(this.service.getById(zone.id), {
      done: (fresh) => {
        this.editingId.set(fresh.id);
        this.form.setValue({ name: fresh.name, fee: fresh.fee });
      },
    });
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { name, fee } = this.form.getRawValue();
    const request = { name: name.trim(), fee: fee! };
    const id = this.editingId();
    this.action.run(id === null ? this.service.create(request) : this.service.update(id, request), {
      success: id === null ? 'Zone ajoutée.' : 'Zone enregistrée.',
      errors: { 500: 'Enregistrement impossible : une zone porte peut-être déjà ce nom.' },
      done: () => {
        this.reset();
        this.load();
      },
    });
  }

  protected async remove(zone: Zone): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Supprimer la zone',
      message: `La zone « ${zone.name} » sera définitivement supprimée. Une zone utilisée par un livreur ou une livraison ne peut pas l'être.`,
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.service.delete(zone.id), {
        success: 'Zone supprimée.',
        errors: { 500: 'Suppression impossible : cette zone est probablement encore utilisée.' },
        done: () => {
          if (this.editingId() === zone.id) {
            this.reset();
          }
          this.load();
        },
      });
    }
  }
}
