import { AbstractControl, ValidationErrors, Validators } from '@angular/forms';

/** Équivalent de @NotBlank : les espaces seuls ne comptent pas. */
export function notBlank(control: AbstractControl): ValidationErrors | null {
  return String(control.value ?? '').trim() ? null : { required: true };
}

export const httpUrl = Validators.pattern(/^\s*https?:\/\/\S+\s*$/i);

/** Équivalent de @Positive / @DecimalMin(inclusive = false). */
export function positive(control: AbstractControl): ValidationErrors | null {
  return control.value === null || control.value === '' || Number(control.value) > 0 ? null : { positive: true };
}

export function integer(control: AbstractControl): ValidationErrors | null {
  return control.value === null || control.value === '' || Number.isInteger(Number(control.value))
    ? null
    : { integer: true };
}

/** Date locale au format YYYY-MM-DD, décalée de n jours. */
export function isoDate(offsetDays = 0): string {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** Équivalent de @Future sur une LocalDate. */
export function futureDate(control: AbstractControl): ValidationErrors | null {
  return !control.value || control.value > isoDate() ? null : { future: true };
}
