import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-delivery-tabs',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="mb-4 flex flex-wrap gap-1" aria-label="Livraisons">
      @for (tab of tabs; track tab.path) {
        <a class="tab" [routerLink]="tab.path" routerLinkActive="tab-active" ariaCurrentWhenActive="page" [routerLinkActiveOptions]="exact">{{ tab.label }}</a>
      }
    </nav>
  `,
})
export class DeliveryTabs {
  protected readonly exact = { paths: 'exact', queryParams: 'ignored', fragment: 'ignored', matrixParams: 'ignored' } as const;
  protected readonly tabs = [
    { label: 'Livraisons', path: '/deliveries' },
    { label: 'Estimer les frais', path: '/deliveries/quote' },
    ...(inject(AuthService).hasRole('ADMIN')
      ? [
          { label: 'Livreurs', path: '/deliveries/couriers' },
          { label: 'Zones', path: '/deliveries/zones' },
        ]
      : []),
  ];
}
