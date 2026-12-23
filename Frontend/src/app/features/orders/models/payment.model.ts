import { StatusMap } from '../../../shared/ui/badge';

export type PaymentStatus = 'PENDING' | 'COMPLETED' | 'FAILED' | 'REFUNDED';
export type PaymentMethod = 'CREDIT_CARD' | 'PAYPAL' | 'TEST_CARD';

export interface Payment {
  id: number;
  orderId: number;
  customerId: string;
  amount: number;
  method: string;
  status: PaymentStatus;
  transactionRef: string;
  createdAt: string;
  completedAt: string | null;
  failedAt: string | null;
  failureReason: string | null;
  refundedAt: string | null;
  refundReason: string | null;
}

export interface PaymentRequest {
  method: PaymentMethod;
  cardNumber: string | null;
}

export const PAYMENT_STATUS: StatusMap<PaymentStatus> = {
  PENDING: { label: 'En cours', tone: 'warning' },
  COMPLETED: { label: 'Payé', tone: 'success' },
  FAILED: { label: 'Refusé', tone: 'danger' },
  REFUNDED: { label: 'Remboursé', tone: 'neutral' },
};

export const PAYMENT_METHODS: Record<PaymentMethod, string> = {
  CREDIT_CARD: 'Carte bancaire',
  PAYPAL: 'PayPal',
  TEST_CARD: 'Carte de test',
};

/** Cartes reconnues par SimulatedPaymentGateway : le paiement est simulé, aucune vraie carte n'est demandée. */
export const TEST_CARDS = [
  { number: '4111111111111111', label: '4111 1111 1111 1111 (acceptée)' },
  { number: '4000000000000002', label: '4000 0000 0000 0002 (refusée par la banque)' },
  { number: '4000000000009995', label: '4000 0000 0000 9995 (fonds insuffisants)' },
];
