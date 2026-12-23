export type MessageStatus = 'SENT' | 'DELIVERED' | 'READ';

export interface Message {
  id: string;
  conversationId: string;
  senderId: string;
  content: string;
  /** ISO UTC à six décimales : comparable comme du texte. */
  sentAt: string;
  status: MessageStatus;
}

export interface Conversation {
  id: string;
  buyerId: string;
  sellerId: string;
  otherUserId: string;
  createdAt: string;
  lastMessageAt: string | null;
  unreadCount: number;
  lastMessage: { senderId: string; preview: string; sentAt: string } | null;
}

/** Du plus récent au plus ancien ; nextBefore vaut null à la fin de l'historique. */
export interface MessagePage {
  items: Message[];
  nextBefore: string | null;
}

/** Trames envoyées par le serveur. clientId reprend celui de l'envoi. */
export type ServerFrame =
  | { type: 'message'; message: Message }
  | { type: 'ack'; message: Message; clientId?: string }
  | { type: 'status'; messageId: string; status: MessageStatus }
  | { type: 'read'; conversationId: string }
  | { type: 'error'; code: number; message: string; clientId?: string }
  | { type: 'pong' };

const RANK: Record<MessageStatus, number> = { SENT: 0, DELIVERED: 1, READ: 2 };

/** Un statut ne recule jamais, même si les notifications arrivent dans le désordre. */
export function withStatus(message: Message, status: MessageStatus): Message {
  return RANK[status] > RANK[message.status] ? { ...message, status } : message;
}

/** Fusion sans doublon, du plus récent au plus ancien. */
export function mergeMessages(current: Message[], incoming: Message[]): Message[] {
  const byId = new Map(current.map((m) => [m.id, m]));
  for (const message of incoming) {
    const known = byId.get(message.id);
    byId.set(message.id, known ? withStatus(message, known.status) : message);
  }
  return [...byId.values()].sort((a, b) => (a.sentAt < b.sentAt ? 1 : a.sentAt > b.sentAt ? -1 : 0));
}
