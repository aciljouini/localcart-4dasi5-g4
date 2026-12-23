import { StatusMap } from '../../../shared/ui/badge';

export type OrderStatus = 'CREATED' | 'PENDING_PAYMENT' | 'CONFIRMED' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED';

export interface OrderItem {
  id: number;
  productId: string;
  sellerId: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface Order {
  id: number;
  customerId: string;
  deliveryAddress: string;
  totalAmount: number;
  status: OrderStatus;
  items: OrderItem[];
  createdAt: string;
  updatedAt: string | null;
  confirmedAt: string | null;
  shippedAt: string | null;
  deliveredAt: string | null;
  cancelledAt: string | null;
  cancellationReason: string | null;
}

export interface CreateOrderRequest {
  customerId: string;
  deliveryAddress: string;
}

export interface UpdateOrderStatusRequest {
  status: OrderStatus;
  reason?: string;
}

/** orderId et sellerId sont absents quand hasPurchased vaut false. */
export interface PurchaseVerification {
  hasPurchased: boolean;
  orderId?: number;
  sellerId?: string;
}

export const ORDER_STATUS: StatusMap<OrderStatus> = {
  CREATED: { label: 'Créée', tone: 'neutral' },
  PENDING_PAYMENT: { label: 'En attente de paiement', tone: 'warning' },
  CONFIRMED: { label: 'Confirmée', tone: 'info' },
  SHIPPED: { label: 'Expédiée', tone: 'info' },
  DELIVERED: { label: 'Livrée', tone: 'success' },
  CANCELLED: { label: 'Annulée', tone: 'danger' },
};
