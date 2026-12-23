import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { Icon, IconName } from '../shared/ui/icon';

@Component({
  selector: 'app-home-page',
  imports: [RouterLink, Icon],
  template: `
    <section class="grid items-center gap-8 py-4 md:grid-cols-2 lg:py-10">
      <div class="text-center md:order-first md:text-left">
        <h1 class="text-4xl leading-tight font-bold tracking-tight text-balance lg:text-5xl">Votre commerce local, dans votre panier</h1>
        <p class="mx-auto mt-5 max-w-prose text-lg text-slate-600 md:mx-0">
          LocalCart est la marketplace qui met en relation les acheteurs et les vendeurs près de chez eux.
        </p>
        <div class="mt-8 flex flex-wrap justify-center gap-3 md:justify-start">
          <button type="button" class="btn btn-primary px-6 py-3" (click)="auth.login()">Se connecter</button>
          <a routerLink="/catalog" class="btn btn-secondary px-6 py-3">Voir le catalogue</a>
        </div>
      </div>
      <img src="logo/logo-cercle.svg" alt="LocalCart" width="1232" height="1232" class="order-first mx-auto h-auto w-full max-w-64 md:order-last md:max-w-md" />
    </section>

    <ul class="mt-8 grid gap-5 md:grid-cols-3">
      @for (feature of features; track feature.title) {
        <li class="card card-body">
          <span class="grid size-11 place-items-center rounded-xl bg-accent-50 text-accent"><app-icon [name]="feature.icon" [size]="22" /></span>
          <h2 class="mt-4 text-lg font-semibold">{{ feature.title }}</h2>
          <p class="mt-2 text-sm leading-relaxed text-slate-600">{{ feature.text }}</p>
        </li>
      }
    </ul>
  `,
})
export class HomePage {
  protected readonly auth = inject(AuthService);
  protected readonly features: { icon: IconName; title: string; text: string }[] = [
    { icon: 'store', title: 'Catalogue local', text: 'Parcourez les produits des vendeurs de votre région, comparez les avis et commandez en ligne.' },
    { icon: 'users', title: 'Communauté', text: 'Suivez vos vendeurs préférés, aimez et partagez leurs publications, publiez les vôtres.' },
    { icon: 'request', title: 'Demandes sur mesure', text: 'Décrivez votre projet, recevez des devis d’artisans et échangez avec eux avant de choisir.' },
  ];
}
