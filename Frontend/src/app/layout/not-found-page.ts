import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found-page',
  imports: [RouterLink],
  template: `
    <div class="card card-body mx-auto max-w-md py-12 text-center">
      <h1 class="text-xl font-semibold">Page introuvable</h1>
      <p class="mt-2 text-sm text-slate-500">Cette adresse ne correspond à aucun écran de LocalCart.</p>
      <a routerLink="/catalog" class="btn btn-primary mt-6">Voir le catalogue</a>
    </div>
  `,
})
export class NotFoundPage {}
