import { Component, computed, inject, input, output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { ChatService } from '../features/chat/services/chat.service';
import { Icon } from '../shared/ui/icon';
import { NAV } from './nav';

@Component({
  selector: 'app-sidebar',
  imports: [RouterLink, RouterLinkActive, Icon],
  host: { class: 'flex h-full flex-col overflow-y-auto bg-[#0f172a] text-slate-300' },
  template: `
    <a routerLink="/" class="m-2 flex h-14 shrink-0 items-center justify-center gap-2 rounded-xl bg-white px-1.5" aria-label="LocalCart, accueil" (click)="navigated.emit()">
      <img src="logo/logo-panier.svg" alt="" class="h-10 w-auto" />
      @if (!collapsed()) {
        <img src="logo/logo-nom.svg" alt="" class="h-7 w-auto" />
      }
    </a>
    <nav class="flex-1 space-y-6 px-3 py-4" aria-label="Navigation principale">
      @for (group of groups(); track group.label) {
        <div>
          <p class="px-3 pb-2 text-xs font-medium text-slate-400" [class.sr-only]="collapsed()">{{ group.label }}</p>
          <ul class="space-y-1">
            @for (item of group.items; track item.path) {
              <li>
                <a
                  [routerLink]="item.path"
                  routerLinkActive="bg-primary text-white hover:bg-primary"
                  ariaCurrentWhenActive="page"
                  [routerLinkActiveOptions]="item.exact ? exact : { exact: false }"
                  class="relative flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium hover:bg-white/10 hover:text-white"
                  [class.justify-center]="collapsed()"
                  [class.ml-6]="item.child && !collapsed()"
                  [attr.title]="collapsed() ? item.label : null"
                  (click)="navigated.emit()"
                >
                  <app-icon [name]="item.icon" /> <span [class.sr-only]="collapsed()">{{ item.label }}</span>
                  @if (item.chat && chat.unreadTotal(); as unread) {
                    <span class="badge bg-accent-700 px-2 text-white" [class]="collapsed() ? 'absolute top-0 right-0' : 'ml-auto'">
                      {{ unread > 99 ? '99+' : unread }}<span class="sr-only"> messages non lus</span>
                    </span>
                  }
                </a>
              </li>
            }
          </ul>
        </div>
      }
    </nav>
  `,
})
export class Sidebar {
  private readonly auth = inject(AuthService);
  protected readonly chat = inject(ChatService);
  /** Réduite : icônes seules. */
  readonly collapsed = input(false);
  readonly navigated = output<void>();
  /** Même chemin exact, mais les filtres de l'URL (?productId=, ?page=) ne désactivent pas l'entrée. */
  protected readonly exact = { paths: 'exact', queryParams: 'ignored', fragment: 'ignored', matrixParams: 'ignored' } as const;

  protected readonly groups = computed(() =>
    NAV.map((group) => ({
      label: group.label,
      items: group.items
        .filter(
          (item) =>
            item.public ||
            (item.guestOnly
              ? !this.auth.isLoggedIn()
              : this.auth.isLoggedIn() && (!item.roles || this.auth.hasAnyRole(item.roles)) && (!item.chat || this.auth.canChat())),
        )
        .map((item) => (item.adminLabel && this.auth.hasRole('ADMIN') ? { ...item, label: item.adminLabel } : item)),
    })).filter((group) => group.items.length > 0),
  );
}
