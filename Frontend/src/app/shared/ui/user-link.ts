import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

/**
 * Lien vers /users/:id. Aucun endpoint ne renvoie le nom d'un utilisateur :
 * on affiche « Moi » ou le début de l'identifiant Keycloak.
 */
@Component({
  selector: 'app-user-link',
  imports: [RouterLink],
  template: `<a class="link" [routerLink]="['/users', id()]" [title]="id()">{{ label() }}</a>`,
})
export class UserLink {
  private readonly auth = inject(AuthService);
  readonly id = input.required<string>();
  protected readonly label = computed(() =>
    this.id() === this.auth.userId() ? 'Moi' : `Utilisateur ${this.id().slice(0, 8)}`,
  );
}
