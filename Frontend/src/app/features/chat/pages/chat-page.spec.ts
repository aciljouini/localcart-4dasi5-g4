import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../../environments/environment';
import { AuthService } from '../../../core/auth/auth.service';
import { Sidebar } from '../../../layout/sidebar';
import { Conversation, Message, MessageStatus } from '../models/chat.model';
import { ChatPage } from './chat-page';

const URL = `${environment.apiUrl}/api/conversations`;

class FakeSocket {
  static all: FakeSocket[] = [];
  static get last(): FakeSocket {
    return FakeSocket.all.at(-1)!;
  }
  onopen?: () => void;
  onmessage?: (event: { data: string }) => void;
  onclose?: () => void;
  readonly sent: Record<string, string>[] = [];
  readonly close = vi.fn();
  constructor(readonly url: string) {
    FakeSocket.all.push(this);
  }
  send(text: string): void {
    this.sent.push(JSON.parse(text));
  }
  receive(frame: unknown): void {
    this.onmessage!({ data: JSON.stringify(frame) });
  }
}

const message = (n: number, senderId: string, status: MessageStatus = 'SENT'): Message => ({
  id: `m${n}`,
  conversationId: 'c1',
  senderId,
  content: `texte ${n}`,
  sentAt: `2026-01-01T10:00:0${n}.000000Z`,
  status,
});
const conversation: Conversation = {
  id: 'c1',
  buyerId: 'me',
  sellerId: 'seller-1',
  otherUserId: 'seller-1',
  createdAt: '2026-01-01T09:00:00.000000Z',
  lastMessageAt: null,
  unreadCount: 0,
  lastMessage: null,
};

describe('Chat', () => {
  let page: ComponentFixture<ChatPage>;
  let sidebar: ComponentFixture<Sidebar>;
  let backend: HttpTestingController;
  const canChat = signal(true);

  const text = (f: ComponentFixture<unknown>) => (f.nativeElement as HTMLElement).textContent!;
  const refresh = async () => {
    await vi.advanceTimersByTimeAsync(0);
    page.detectChanges();
    sidebar.detectChanges();
  };
  const answerLists = (list: Conversation[]) =>
    backend.match(URL).filter((r) => !r.cancelled).forEach((r) => r.flush(list));
  const answerHistory = (items: Message[], nextBefore: string | null = null) =>
    backend.expectOne((r) => r.url === `${URL}/c1/messages`).flush({ items, nextBefore });
  const answerReads = () => backend.match(`${URL}/c1/read`).map((r) => r.flush(null)).length;

  beforeEach(async () => {
    vi.useFakeTimers();
    vi.stubGlobal('WebSocket', FakeSocket);
    FakeSocket.all = [];
    canChat.set(true);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: { userId: signal('me'), isLoggedIn: signal(true), canChat, hasRole: () => false, hasAnyRole: () => true, freshToken: async () => 'jwt' },
        },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    sidebar = TestBed.createComponent(Sidebar);
    page = TestBed.createComponent(ChatPage);
    await refresh();
    FakeSocket.last.onopen!();
    answerLists([conversation]);
    await refresh();
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  const open = async (items: Message[], nextBefore: string | null = null) => {
    page.componentRef.setInput('conversation', 'c1');
    await refresh();
    answerHistory(items, nextBefore);
    await refresh();
  };
  const submit = async (value: string) => {
    const input = page.nativeElement.querySelector('input') as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    page.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
    await refresh();
    return input;
  };

  it('se connecte à la Gateway avec le token courant', () => {
    expect(FakeSocket.last.url).toBe('ws://localhost:8090/ws/chat?access_token=jwt');
  });

  it('sans accès au chat (ADMIN) : ferme la connexion, ne se reconnecte pas et masque l’entrée du menu', async () => {
    expect(sidebar.nativeElement.querySelector('a[href="/chat"]')).not.toBeNull();
    canChat.set(false);
    await refresh();
    await vi.advanceTimersByTimeAsync(60_000);
    expect(FakeSocket.all.length).toBe(1);
    expect(FakeSocket.last.close).toHaveBeenCalled();
    backend.expectNone(URL);
    expect(sidebar.nativeElement.querySelector('a[href="/chat"]')).toBeNull();
  });

  it('compte les non-lus dans la liste et la barre latérale, puis les remet à zéro à l’ouverture', async () => {
    FakeSocket.last.receive({ type: 'message', message: message(1, 'seller-1') });
    await refresh();
    expect(text(sidebar)).toContain('1 messages non lus');
    expect(text(page)).toContain('texte 1');

    await open([message(1, 'seller-1')]);
    expect(answerReads()).toBe(1);
    expect(text(sidebar)).not.toContain('messages non lus');
  });

  it('envoie, vide le champ à l’accusé de réception et suit les statuts', async () => {
    await open([]);
    const input = await submit('Bonjour');
    const frame = FakeSocket.last.sent.at(-1)!;
    expect(frame).toMatchObject({ type: 'message', conversationId: 'c1', content: 'Bonjour' });
    expect(input.value).toBe('Bonjour');

    FakeSocket.last.receive({ type: 'ack', message: message(1, 'me'), clientId: frame['clientId'] });
    await refresh();
    expect(input.value).toBe('');
    expect(text(page)).toContain('Envoyé');

    FakeSocket.last.receive({ type: 'read', conversationId: 'c1' });
    FakeSocket.last.receive({ type: 'status', messageId: 'm1', status: 'DELIVERED' });
    await refresh();
    expect(text(page)).toContain('Lu');
    expect(text(page)).not.toContain('Distribué');
  });

  it('garde le texte saisi si le serveur refuse le message', async () => {
    await open([]);
    const input = await submit('Bonjour');
    FakeSocket.last.receive({ type: 'error', code: 503, message: 'Base arrêtée', clientId: FakeSocket.last.sent.at(-1)!['clientId'] });
    await refresh();
    expect(input.value).toBe('Bonjour');
    expect(input.readOnly).toBe(false);
  });

  it('charge les messages précédents', async () => {
    await open([message(5, 'me')], message(5, 'me').sentAt);
    const button = [...page.nativeElement.querySelectorAll('button')].find((b: HTMLElement) => b.textContent!.includes('précédents'));
    button.click();
    const request = backend.expectOne((r) => r.url === `${URL}/c1/messages`);
    expect(request.request.params.get('before')).toBe(message(5, 'me').sentAt);
    request.flush({ items: [message(4, 'me')], nextBefore: null });
    await refresh();
    expect(text(page)).toContain('texte 4');
    expect(text(page)).not.toContain('précédents');
  });

  it('se reconnecte avec un délai croissant et recharge les messages manqués', async () => {
    await open([]);
    FakeSocket.last.onclose!();
    await vi.advanceTimersByTimeAsync(1000);
    expect(FakeSocket.all.length).toBe(2);
    FakeSocket.last.onclose!();
    await vi.advanceTimersByTimeAsync(1000);
    expect(FakeSocket.all.length).toBe(2);
    await vi.advanceTimersByTimeAsync(1000);
    expect(FakeSocket.all.length).toBe(3);

    FakeSocket.last.onopen!();
    answerHistory([message(3, 'seller-1')]);
    await refresh();
    expect(text(page)).toContain('texte 3');
  });

  it('abandonne une connexion qui ne répond plus aux pings', async () => {
    await vi.advanceTimersByTimeAsync(10_000);
    expect(FakeSocket.all[0].close).toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(1000);
    expect(FakeSocket.all.length).toBe(2);
  });
});
