import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { UserNameService } from '../../core/users/user-name.service';

/**
 * Lien vers /users/:id : « Moi » ou le nom d'utilisateur.
 * Sans lien, lire directement UserNameService.name(id).
 */
@Component({
  selector: 'app-user-link',
  imports: [RouterLink],
  template: `<a class="link" [routerLink]="['/users', id()]" [title]="id()">{{ label() }}</a>`,
})
export class UserLink {
  private readonly auth = inject(AuthService);
  private readonly names = inject(UserNameService);
  readonly id = input.required<string>();
  protected readonly label = computed(() =>
    this.id() === this.auth.userId() ? 'Moi' : this.names.name(this.id()),
  );
}
