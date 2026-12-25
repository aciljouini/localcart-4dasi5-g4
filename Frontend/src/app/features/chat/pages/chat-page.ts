import { DatePipe } from '@angular/common';
import { Component, ElementRef, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { ToastService } from '../../../core/toast/toast.service';
import { UserNameService } from '../../../core/users/user-name.service';
import { Icon } from '../../../shared/ui/icon';
import { PageHeader } from '../../../shared/ui/page-header';
import { State } from '../../../shared/ui/state';
import { UserLink } from '../../../shared/ui/user-link';
import { Action, Loader } from '../../../shared/util/async-state';
import { MessageBubble } from '../components/message-bubble';
import { Conversation, Message, MessagePage, ServerFrame, mergeMessages, withStatus } from '../models/chat.model';
import { ChatService } from '../services/chat.service';

/** /chat?conversation=<id> : mes conversations à gauche, les messages de celle choisie à droite. */
@Component({
  selector: 'app-chat-page',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, Icon, PageHeader, State, UserLink, MessageBubble],
  host: { '(document:visibilitychange)': 'markRead()' },
  template: `
    <app-page-header heading="Chat" subtitle="Vos échanges avec les acheteurs et les vendeurs" />

    @if (!chat.online()) {
      <p class="mb-4 rounded-lg bg-amber-100 px-4 py-2 text-sm text-amber-900" role="status">
        Connexion au chat en cours… Les nouveaux messages s'afficheront dès qu'elle sera établie.
      </p>
    }

    <div class="card grid h-[calc(100dvh-16rem)] min-h-96 overflow-hidden lg:grid-cols-[20rem_1fr]">
      <section class="overflow-y-auto border-slate-200 lg:block lg:border-r" [class.hidden]="conversation()" aria-label="Conversations">
        <app-state
          class="block"
          [loader]="list"
          [empty]="list.data() && !chat.conversations().length ? 'Aucune conversation. Contactez un vendeur depuis la fiche d’un produit.' : ''"
          icon="chat"
          (retry)="loadList()"
        />
        <ul class="divide-y divide-slate-100">
          @for (c of chat.conversations(); track c.id) {
            <li>
              <a
                routerLink="/chat"
                [queryParams]="{ conversation: c.id }"
                class="flex items-start gap-3 px-4 py-3 hover:bg-slate-50"
                [class.bg-primary-50]="c.id === conversation()"
                [attr.aria-current]="c.id === conversation() ? 'true' : null"
              >
                <span class="grid size-9 shrink-0 place-items-center rounded-full bg-primary-100 text-primary-700"><app-icon name="user" [size]="16" /></span>
                <span class="min-w-0 flex-1">
                  <span class="flex items-baseline justify-between gap-2">
                    <span class="truncate text-sm font-medium text-slate-900" [title]="c.otherUserId">{{ names.name(c.otherUserId) }}</span>
                    @if (c.lastMessageAt) {
                      <span class="shrink-0 text-xs text-slate-500">{{ c.lastMessageAt | date: 'dd/MM HH:mm' }}</span>
                    }
                  </span>
                  <span class="flex items-center justify-between gap-2">
                    <span class="truncate text-sm" [class]="c.unreadCount ? 'font-medium text-slate-900' : 'text-slate-500'">{{ preview(c) }}</span>
                    @if (c.unreadCount) {
                      <span class="badge bg-accent-700 text-white">{{ c.unreadCount }}<span class="sr-only"> non lus</span></span>
                    }
                  </span>
                </span>
              </a>
            </li>
          }
        </ul>
      </section>

      <section class="min-h-0 min-w-0 flex-col lg:flex" [class]="conversation() ? 'flex' : 'hidden'" aria-label="Messages">
        @if (conversation()) {
          <header class="flex items-center gap-3 border-b border-slate-200 px-4 py-3 text-sm">
            <a routerLink="/chat" class="btn btn-ghost px-2 lg:hidden" aria-label="Retour aux conversations"><app-icon name="back" /></a>
            @if (selected(); as c) {
              <app-user-link [id]="c.otherUserId" />
              <span class="badge bg-slate-100 text-slate-700">{{ c.otherUserId === c.sellerId ? 'Vendeur' : 'Acheteur' }}</span>
            }
          </header>

          <!-- Ordre inversé : la zone s'ouvre sur le dernier message et ne saute pas quand on charge les anciens. -->
          <div #scroller class="flex min-h-0 flex-1 flex-col-reverse gap-3 overflow-y-auto p-4">
            @for (message of messages(); track message.id) {
              <app-message-bubble [message]="message" [mine]="message.senderId === auth.userId()" />
            }
            <app-state
              class="block"
              [loader]="history"
              [empty]="history.data() && !messages().length ? 'Aucun message. Écrivez le premier.' : ''"
              icon="chat"
              (retry)="loadHistory()"
            />
            @if (nextBefore()) {
              <div class="text-center">
                <button type="button" class="btn btn-secondary btn-sm" [disabled]="older.busy()" (click)="loadOlder()">Charger les messages précédents</button>
              </div>
            }
          </div>

          <form class="flex gap-3 border-t border-slate-200 p-4" (submit)="send($event)">
            <input class="input" type="text" maxlength="2000" autocomplete="off" placeholder="Votre message" aria-label="Votre message" [formControl]="draft" [readOnly]="sending()" />
            <button type="submit" class="btn btn-primary" [disabled]="sending() || !chat.online() || !history.data()">Envoyer</button>
          </form>
        } @else {
          <div class="flex flex-1 flex-col items-center justify-center gap-3 p-6 text-center text-sm text-slate-500">
            <app-icon name="chat" class="text-slate-400" [size]="24" />
            Choisissez une conversation pour afficher ses messages.
          </div>
        }
      </section>
    </div>
  `,
})
export class ChatPage {
  protected readonly auth = inject(AuthService);
  protected readonly chat = inject(ChatService);
  protected readonly names = inject(UserNameService);
  private readonly toasts = inject(ToastService);

  /** Paramètre ?conversation= de l'URL. */
  readonly conversation = input<string>();

  protected readonly list = new Loader<Conversation[]>();
  protected readonly history = new Loader<MessagePage>({
    403: 'Vous ne participez pas à cette conversation.',
    404: "Cette conversation n'existe pas.",
  });
  protected readonly older = new Action();
  protected readonly messages = signal<Message[]>([]);
  protected readonly nextBefore = signal<string | null>(null);
  protected readonly draft = new FormControl('', { nonNullable: true });
  protected readonly sending = signal(false);
  protected readonly selected = computed(() => this.chat.conversations().find((c) => c.id === this.conversation()));
  private readonly scroller = viewChild<ElementRef<HTMLElement>>('scroller');

  constructor() {
    this.loadList();
    effect(() => {
      const id = this.conversation();
      untracked(() => {
        this.messages.set([]);
        this.nextBefore.set(null);
        this.history.data.set(null);
        this.draft.setValue('');
        if (id) {
          this.loadHistory();
        }
      });
    });
    this.chat.frames.pipe(takeUntilDestroyed()).subscribe((frame) => this.onFrame(frame));
    this.chat.reconnected.pipe(takeUntilDestroyed()).subscribe(() => {
      if (this.conversation()) {
        this.loadHistory();
      }
    });
  }

  protected loadList(): void {
    this.list.run(this.chat.refresh());
  }

  protected loadHistory(): void {
    this.history.run(this.chat.history(this.conversation()!), (page) => {
      // Repart de la première page, en gardant ce qui est arrivé en direct pendant l'appel.
      const oldest = page.items.at(-1)?.sentAt ?? '';
      this.messages.update((current) => mergeMessages(current.filter((m) => m.sentAt >= oldest), page.items));
      this.nextBefore.set(page.nextBefore);
      this.markRead();
    });
  }

  protected loadOlder(): void {
    const id = this.conversation()!;
    this.older.run(this.chat.history(id, this.nextBefore()), {
      done: (page) => {
        if (this.conversation() === id) {
          this.messages.update((current) => mergeMessages(current, page.items));
          this.nextBefore.set(page.nextBefore);
        }
      },
    });
  }

  protected async send(event: Event): Promise<void> {
    event.preventDefault();
    const id = this.conversation()!;
    const content = this.draft.value.trim();
    // Entrée valide aussi le formulaire quand le bouton est désactivé.
    if (!content || this.sending() || !this.history.data()) {
      return;
    }
    this.sending.set(true);
    try {
      await this.chat.send(id, content);
      if (this.conversation() === id) {
        this.draft.setValue('');
        this.scroller()?.nativeElement.scrollTo({ top: 0 });
      }
    } catch (error) {
      // Le texte reste dans le champ : rien n'est perdu.
      this.toasts.error((error as Error).message);
    } finally {
      this.sending.set(false);
    }
  }

  /** Un message n'est « lu » que si la conversation est chargée et l'onglet visible. */
  protected markRead(): void {
    const id = this.conversation();
    if (id && this.history.data() && document.visibilityState === 'visible') {
      this.chat.markRead(id);
    }
  }

  protected preview(c: Conversation): string {
    if (!c.lastMessage) {
      return 'Aucun message';
    }
    return (c.lastMessage.senderId === this.auth.userId() ? 'Vous : ' : '') + c.lastMessage.preview;
  }

  private onFrame(frame: ServerFrame): void {
    const id = this.conversation();
    const me = this.auth.userId();
    if ((frame.type === 'message' || frame.type === 'ack') && frame.message.conversationId === id) {
      this.messages.update((list) => mergeMessages(list, [frame.message]));
      if (frame.message.senderId !== me) {
        this.markRead();
      }
    } else if (frame.type === 'status') {
      this.messages.update((list) => list.map((m) => (m.id === frame.messageId ? withStatus(m, frame.status) : m)));
    } else if (frame.type === 'read' && frame.conversationId === id) {
      this.messages.update((list) => list.map((m) => (m.senderId === me ? withStatus(m, 'READ') : m)));
    }
  }
}
