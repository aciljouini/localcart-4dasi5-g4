import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { Observable, Subject, tap } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { AuthService } from '../../../core/auth/auth.service';
import { Conversation, Message, MessagePage, ServerFrame } from '../models/chat.model';

const WS_URL = environment.apiUrl.replace(/^http/, 'ws') + '/ws/chat';
const MAX_RETRY_DELAY = 30_000;
const PING_INTERVAL = 30_000;
const REPLY_TIMEOUT = 10_000;
const UNCONFIRMED = "Envoi non confirmé : vérifiez la conversation avant de renvoyer le message.";

interface PendingSend {
  resolve: (message: Message) => void;
  reject: (error: Error) => void;
  timer: ReturnType<typeof setTimeout>;
}

/**
 * chat-service : API REST /api/conversations et WebSocket /ws/chat.
 * Une seule connexion pour toute l'application, ouverte tant qu'un acheteur ou un vendeur est connecté (jamais pour un ADMIN) :
 * le compteur de non-lus de la barre latérale reste à jour sur toutes les pages.
 */
@Injectable({ providedIn: 'root' })
export class ChatService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly url = `${environment.apiUrl}/api/conversations`;

  readonly conversations = signal<Conversation[]>([]);
  readonly unreadTotal = computed(() => this.conversations().reduce((sum, c) => sum + c.unreadCount, 0));
  readonly online = signal(false);
  readonly frames = new Subject<ServerFrame>();
  /** Connexion rétablie après une coupure : des messages ont pu être manqués. */
  readonly reconnected = new Subject<void>();

  private socket: WebSocket | null = null;
  /** Change à chaque ouverture ou arrêt : une ouverture devenue inutile s'abandonne. */
  private attempt = 0;
  private retries = 0;
  private interrupted = false;
  private retryTimer?: ReturnType<typeof setTimeout>;
  private pingTimer?: ReturnType<typeof setInterval>;
  private pongTimer?: ReturnType<typeof setTimeout>;
  private readonly pending = new Map<string, PendingSend>();
  private nextClientId = 0;

  constructor() {
    effect(() => {
      const userId = this.auth.canChat() ? this.auth.userId() : '';
      untracked(() => {
        this.stop();
        if (userId) {
          void this.connect();
        }
      });
    });
  }

  // ---- REST ----

  start(sellerId: string): Observable<Conversation> {
    return this.http
      .post<Conversation>(this.url, { sellerId })
      .pipe(tap((c) => this.conversations.update((list) => [c, ...list.filter((other) => other.id !== c.id)])));
  }

  refresh(): Observable<Conversation[]> {
    return this.http.get<Conversation[]>(this.url).pipe(tap((list) => this.conversations.set(list)));
  }

  history(conversationId: string, before: string | null = null, size = 30): Observable<MessagePage> {
    const params: Record<string, string | number> = before === null ? { size } : { size, before };
    return this.http.get<MessagePage>(`${this.url}/${encodeURIComponent(conversationId)}/messages`, { params });
  }

  markRead(conversationId: string): void {
    this.patch(conversationId, { unreadCount: 0 });
    this.http.put<void>(`${this.url}/${encodeURIComponent(conversationId)}/read`, null).subscribe({
      next: () => this.patch(conversationId, { unreadCount: 0 }),
      // Sans conséquence pour l'utilisateur : retenté à la prochaine ouverture de la conversation.
      error: (error: unknown) => console.error('Conversation non marquée lue', error),
    });
  }

  // ---- WebSocket ----

  /** Résolue quand le serveur a enregistré le message ; rejetée avec un texte affichable sinon. */
  send(conversationId: string, content: string): Promise<Message> {
    const socket = this.socket;
    if (!this.online() || !socket) {
      return Promise.reject(new Error("Connexion au chat interrompue : le message n'est pas envoyé."));
    }
    const clientId = String(++this.nextClientId);
    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => this.settle(clientId)?.reject(new Error(UNCONFIRMED)), REPLY_TIMEOUT);
      this.pending.set(clientId, { resolve, reject, timer });
      socket.send(JSON.stringify({ type: 'message', conversationId, content, clientId }));
    });
  }

  private async connect(): Promise<void> {
    const attempt = ++this.attempt;
    // Token relu à chaque ouverture : celui de la connexion précédente a pu expirer.
    const token = await this.auth.freshToken();
    if (attempt !== this.attempt) {
      return;
    }
    if (!token) {
      this.retryLater();
      return;
    }
    const socket = new WebSocket(`${WS_URL}?access_token=${encodeURIComponent(token)}`);
    this.socket = socket;
    socket.onopen = () => {
      this.online.set(true);
      this.ping();
      this.pingTimer = setInterval(() => this.ping(), PING_INTERVAL);
      this.refreshQuietly();
      if (this.interrupted) {
        this.interrupted = false;
        this.reconnected.next();
      }
    };
    socket.onmessage = (event) => this.onFrame(JSON.parse(event.data as string) as ServerFrame);
    socket.onclose = () => this.onClosed(socket);
  }

  private onClosed(socket: WebSocket): void {
    if (this.socket === socket) {
      this.closeSocket();
      this.retryLater();
    }
  }

  /** 1 s, 2 s, 4 s… jusqu'à 30 s, avec une part aléatoire pour ne pas reconnecter tout le monde ensemble. */
  private retryLater(): void {
    this.interrupted = true;
    const delay = Math.min(1000 * 2 ** this.retries++, MAX_RETRY_DELAY);
    this.retryTimer = setTimeout(() => void this.connect(), delay * (0.75 + Math.random() / 4));
  }

  private stop(): void {
    this.attempt++;
    clearTimeout(this.retryTimer);
    this.closeSocket();
    this.retries = 0;
    this.interrupted = false;
    this.conversations.set([]);
  }

  private closeSocket(): void {
    const socket = this.socket;
    this.socket = null;
    this.online.set(false);
    clearInterval(this.pingTimer);
    clearTimeout(this.pongTimer);
    socket?.close();
    for (const clientId of [...this.pending.keys()]) {
      this.settle(clientId)?.reject(new Error(UNCONFIRMED));
    }
  }

  /** Détecte une connexion morte que le navigateur croit encore ouverte. */
  private ping(): void {
    const socket = this.socket;
    if (socket) {
      socket.send(JSON.stringify({ type: 'ping' }));
      clearTimeout(this.pongTimer);
      this.pongTimer = setTimeout(() => this.onClosed(socket), REPLY_TIMEOUT);
    }
  }

  private onFrame(frame: ServerFrame): void {
    switch (frame.type) {
      case 'pong':
        clearTimeout(this.pongTimer);
        this.retries = 0;
        return;
      case 'message':
        this.applyToList(frame.message);
        break;
      case 'ack':
        this.applyToList(frame.message);
        this.settle(frame.clientId)?.resolve(frame.message);
        break;
      case 'error':
        this.settle(frame.clientId)?.reject(new Error(frame.message));
        break;
    }
    this.frames.next(frame);
  }

  /** Retire l'envoi en attente et le renvoie, pour qu'il ne soit conclu qu'une fois. */
  private settle(clientId: string | undefined): PendingSend | undefined {
    const send = clientId === undefined ? undefined : this.pending.get(clientId);
    if (send) {
      clearTimeout(send.timer);
      this.pending.delete(clientId!);
    }
    return send;
  }

  private applyToList(message: Message): void {
    const conversation = this.conversations().find((c) => c.id === message.conversationId);
    if (!conversation) {
      this.refreshQuietly(); // première prise de contact d'un acheteur
      return;
    }
    if (conversation.lastMessageAt && conversation.lastMessageAt >= message.sentAt) {
      return; // déjà compté dans une liste reçue entre-temps
    }
    const mine = message.senderId === this.auth.userId();
    const updated: Conversation = {
      ...conversation,
      lastMessageAt: message.sentAt,
      lastMessage: { senderId: message.senderId, preview: message.content.slice(0, 100), sentAt: message.sentAt },
      unreadCount: conversation.unreadCount + (mine ? 0 : 1),
    };
    this.conversations.update((list) => [updated, ...list.filter((c) => c.id !== updated.id)]);
  }

  private refreshQuietly(): void {
    this.refresh().subscribe({ error: (error: unknown) => console.error('Conversations non chargées', error) });
  }

  private patch(conversationId: string, changes: Partial<Conversation>): void {
    this.conversations.update((list) => list.map((c) => (c.id === conversationId ? { ...c, ...changes } : c)));
  }
}
