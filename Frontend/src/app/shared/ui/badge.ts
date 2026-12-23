import { Component, computed, input } from '@angular/core';

export type Tone = 'neutral' | 'info' | 'success' | 'warning' | 'danger';

const TONES: Record<Tone, string> = {
  neutral: 'bg-slate-100 text-slate-700',
  info: 'bg-sky-100 text-sky-800',
  success: 'bg-emerald-100 text-emerald-800',
  warning: 'bg-amber-100 text-amber-900',
  danger: 'bg-red-100 text-red-800',
};

/** Libellé et couleur d'une valeur d'enum du backend. */
export type StatusMap<S extends string> = Record<S, { label: string; tone: Tone }>;

@Component({
  selector: 'app-badge',
  template: `<span class="badge" [class]="tones[view().tone]">{{ view().label }}</span>`,
})
export class Badge {
  readonly value = input.required<string>();
  readonly map = input<Record<string, { label: string; tone: Tone }>>({});
  protected readonly tones = TONES;
  protected readonly view = computed(
    () => this.map()[this.value()] ?? { label: this.value(), tone: 'neutral' as Tone },
  );
}
