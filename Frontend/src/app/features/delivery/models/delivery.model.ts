import { StatusMap } from '../../../shared/ui/badge';

export type DeliveryStatus =
  | 'PENDING'
  | 'ASSIGNED'
  | 'PICKED_UP'
  | 'IN_TRANSIT'
  | 'DELIVERED'
  | 'FAILED'
  | 'RETURNED'
  | 'CANCELLED';

export interface Delivery {
  id: number;
  orderId: string;
  sellerId: string;
  customerId: string;
  deliveryAddress: string;
  zoneId: number | null;
  zoneName: string | null;
  courierId: number | null;
  courierName: string | null;
  status: DeliveryStatus;
  deliveryFee: number;
  attempts: number;
  estimatedAt: string | null;
  deliveredAt: string | null;
  createdAt: string;
}

export interface DeliveryRequest {
  orderId: string;
  sellerId: string;
  customerId: string;
  deliveryAddress: string;
  zoneId: number;
}

export interface AssignCourierRequest {
  courierId: number;
  estimatedAt: string | null;
}

export interface StatusUpdateRequest {
  status: DeliveryStatus;
  note: string | null;
}

export interface TrackingEvent {
  id: number;
  deliveryId: number;
  status: DeliveryStatus;
  note: string | null;
  createdAt: string;
}

export interface TrackingHistory {
  deliveryId: number;
  events: TrackingEvent[];
}

export interface DeliveryQuoteRequest {
  city: string;
  sellerCount: number;
}

export interface DeliveryQuote {
  zone: string;
  feePerParcel: number;
  totalFee: number;
}

export const DELIVERY_STATUS: StatusMap<DeliveryStatus> = {
  PENDING: { label: 'En attente', tone: 'neutral' },
  ASSIGNED: { label: 'Livreur affecté', tone: 'info' },
  PICKED_UP: { label: 'Colis récupéré', tone: 'info' },
  IN_TRANSIT: { label: 'En route', tone: 'info' },
  DELIVERED: { label: 'Livrée', tone: 'success' },
  FAILED: { label: 'Échec de livraison', tone: 'danger' },
  RETURNED: { label: 'Retournée au vendeur', tone: 'warning' },
  CANCELLED: { label: 'Annulée', tone: 'danger' },
};

export const MAX_ATTEMPTS = 3;

/**
 * Transitions proposées, d'après DeliveryStateMachine. PENDING -> ASSIGNED n'y figure pas :
 * cette étape passe par PUT /deliveries/{id}/assign, qui enregistre aussi le livreur.
 */
export function nextStatuses(delivery: Delivery): { status: DeliveryStatus; label: string; danger?: boolean }[] {
  switch (delivery.status) {
    case 'PENDING':
      return [{ status: 'CANCELLED', label: 'Annuler la livraison', danger: true }];
    case 'ASSIGNED':
      return [
        { status: 'PICKED_UP', label: 'Colis récupéré' },
        { status: 'CANCELLED', label: 'Annuler la livraison', danger: true },
      ];
    case 'PICKED_UP':
      return [{ status: 'IN_TRANSIT', label: 'Colis en route' }];
    case 'IN_TRANSIT':
      return [
        { status: 'DELIVERED', label: 'Colis livré' },
        { status: 'FAILED', label: 'Signaler un échec', danger: true },
      ];
    case 'FAILED':
      return [
        ...(delivery.attempts < MAX_ATTEMPTS ? [{ status: 'ASSIGNED' as const, label: 'Nouvelle tentative' }] : []),
        { status: 'RETURNED', label: 'Retourner au vendeur', danger: true },
      ];
    default:
      return [];
  }
}
