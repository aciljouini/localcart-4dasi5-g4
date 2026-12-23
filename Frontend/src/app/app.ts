import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ToastHost } from './core/toast/toast-host';
import { ConfirmHost } from './shared/ui/confirm-host';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ToastHost, ConfirmHost],
  template: `
    <router-outlet />
    <app-confirm-host />
    <app-toast-host />
  `,
})
export class App {}
