import { StatusMap } from '../../../shared/ui/badge';

export type QuoteStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'EXPIRED';
export type MessageSenderType = 'CUSTOMER' | 'SELLER';

export interface Quote {
  id: number;
  requestId: number;
  artisanId: string;
  price: number;
  deliveryDays: number;
  message: string | null;
  validUntil: string;
  status: QuoteStatus;
  createdAt: string;
  messagesCount: number | null;
}

export interface CreateQuote {
  price: number;
  deliveryDays: number;
  message: string | null;
  validUntil: string;
}

export interface QuoteMessage {
  id: number;
  quoteId: number;
  senderId: string;
  senderType: MessageSenderType;
  content: string;
  sentAt: string;
}

export const QUOTE_STATUS: StatusMap<QuoteStatus> = {
  PENDING: { label: 'En attente', tone: 'warning' },
  ACCEPTED: { label: 'Accepté', tone: 'success' },
  REJECTED: { label: 'Refusé', tone: 'danger' },
  EXPIRED: { label: 'Expiré', tone: 'neutral' },
};
