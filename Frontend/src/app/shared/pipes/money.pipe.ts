import { formatCurrency, getCurrencySymbol } from '@angular/common';
import { LOCALE_ID, Pipe, PipeTransform, inject } from '@angular/core';
import { environment } from '../../../environments/environment';

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: number | null | undefined): string {
    return value == null
      ? '—'
      : formatCurrency(value, this.locale, getCurrencySymbol(environment.currency, 'narrow'), environment.currency);
  }
}
