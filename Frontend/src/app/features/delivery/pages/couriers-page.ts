import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { Field } from '../../../shared/ui/field';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { Action, Loader } from '../../../shared/util/async-state';
import { notBlank } from '../../../shared/util/validators';
import { DeliveryTabs } from '../components/delivery-tabs';
import { Courier } from '../models/courier.model';
import { Zone } from '../models/zone.model';
import { CourierService } from '../services/courier.service';
import { ZoneService } from '../services/zone.service';

@Component({
  selector: 'app-couriers-page',
  imports: [ReactiveFormsModule, Field, Icon, PageHeader, State, DeliveryTabs],
  template: `
    <app-page-header heading="Livreurs" />
    <app-delivery-tabs />
    <div class="grid items-start gap-6 lg:grid-cols-3">
      <section class="card lg:col-span-2">
        <app-state [loader]="couriers" [empty]="couriers.data()?.length === 0 ? 'Aucun livreur enregistré.' : ''" icon="truck" (retry)="load()" />
        @if (couriers.data()?.length) {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Nom</th><th>Téléphone</th><th>Zone</th><th>Disponibilité</th><th><span class="sr-only">Actions</span></th></tr></thead>
              <tbody>
                @for (courier of couriers.data(); track courier.id) {
                  <tr>
                    <td class="font-medium text-slate-900">{{ courier.name }}</td>
                    <td class="whitespace-nowrap">{{ courier.phone }}</td>
                    <td>{{ courier.zoneName ?? '—' }}</td>
                    <td>
                      <button type="button" class="btn btn-secondary btn-sm" [disabled]="action.busy()" (click)="toggle(courier)">
                        <span class="size-2 rounded-full" [class]="courier.available ? 'bg-emerald-600' : 'bg-slate-400'"></span>
                        {{ courier.available ? 'Disponible' : 'Indisponible' }}
                      </button>
                    </td>
                    <td class="text-right whitespace-nowrap">
                      <button type="button" class="btn btn-ghost px-2" [attr.aria-label]="'Modifier ' + courier.name" [disabled]="action.busy()" (click)="edit(courier)"><app-icon name="edit" /></button>
                      <button type="button" class="btn btn-ghost px-2" [attr.aria-label]="'Supprimer ' + courier.name" [disabled]="action.busy()" (click)="remove(courier)"><app-icon name="trash" /></button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      <form class="card card-body space-y-4" [formGroup]="form" (ngSubmit)="submit()">
        <h2 class="card-title">{{ editingId() === null ? 'Nouveau livreur' : 'Modifier le livreur' }}</h2>
        <app-field label="Nom" [control]="form.controls.name"><input class="input" formControlName="name" /></app-field>
        <app-field label="Téléphone" [control]="form.controls.phone"><input class="input" type="tel" formControlName="phone" /></app-field>
        <app-field label="Zone" [control]="form.controls.zoneId" [hint]="zones.error() ?? (zones.data()?.length === 0 ? 'Créez d’abord une zone.' : '')">
          <select class="input" formControlName="zoneId">
            <option [ngValue]="null" disabled>Choisir</option>
            @for (zone of zones.data() ?? []; track zone.id) {
              <option [ngValue]="zone.id">{{ zone.name }}</option>
            }
          </select>
        </app-field>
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
export class CouriersPage {
  private readonly service = inject(CourierService);
  private readonly confirm = inject(ConfirmService);

  protected readonly couriers = new Loader<Courier[]>();
  protected readonly zones = new Loader<Zone[]>();
  protected readonly action = new Action();
  protected readonly editingId = signal<number | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', notBlank],
    phone: ['', notBlank],
    zoneId: [null as number | null, Validators.required],
  });

  constructor() {
    this.load();
    this.zones.run(inject(ZoneService).list());
  }

  protected load(): void {
    this.couriers.run(this.service.list());
  }

  protected reset(): void {
    this.editingId.set(null);
    this.form.reset();
  }

  /** Relit le livreur : la liste affichée peut dater. */
  protected edit(courier: Courier): void {
    this.action.run(this.service.getById(courier.id), {
      done: (fresh) => {
        this.editingId.set(fresh.id);
        this.form.setValue({ name: fresh.name, phone: fresh.phone, zoneId: fresh.zoneId });
      },
    });
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { name, phone, zoneId } = this.form.getRawValue();
    const request = { name: name.trim(), phone: phone.trim(), zoneId: zoneId! };
    const id = this.editingId();
    this.action.run(id === null ? this.service.create(request) : this.service.update(id, request), {
      success: id === null ? 'Livreur ajouté.' : 'Livreur enregistré.',
      done: () => {
        this.reset();
        this.load();
      },
    });
  }

  protected toggle(courier: Courier): void {
    this.action.run(this.service.setAvailability(courier.id, !courier.available), {
      success: courier.available ? 'Livreur marqué indisponible.' : 'Livreur marqué disponible.',
      done: () => this.load(),
    });
  }

  protected async remove(courier: Courier): Promise<void> {
    const answer = await this.confirm.ask({
      title: 'Supprimer le livreur',
      message: `${courier.name} sera définitivement supprimé. Un livreur déjà affecté à une livraison ne peut pas l'être : marquez-le plutôt indisponible.`,
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (answer !== null) {
      this.action.run(this.service.delete(courier.id), {
        success: 'Livreur supprimé.',
        errors: { 500: 'Suppression impossible : ce livreur est probablement affecté à une livraison.' },
        done: () => {
          if (this.editingId() === courier.id) {
            this.reset();
          }
          this.load();
        },
      });
    }
  }
}
