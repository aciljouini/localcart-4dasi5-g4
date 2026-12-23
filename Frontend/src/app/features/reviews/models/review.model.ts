import { StatusMap } from '../../../shared/ui/badge';

export type ReviewStatus = 'PUBLISHED' | 'HIDDEN' | 'REPORTED';

export interface SellerReply {
  id: string;
  reviewId: string;
  sellerId: string;
  text: string;
  createdAt: string;
}

export interface Review {
  id: string;
  productId: string;
  customerId: string;
  sellerId: string;
  orderId: string;
  rating: number;
  comment: string | null;
  status: ReviewStatus;
  createdAt: string;
  reportCount: number;
  reply: SellerReply | null;
}

export interface Report {
  id: string;
  reviewId: string;
  reporterId: string;
  reason: string;
  createdAt: string;
}

export interface RatingSummary {
  productId: string;
  average: number;
  count: number;
  /** Nombre d'avis par note, clés '1' à '5'. */
  distribution: Record<string, number>;
}

export interface CreateReviewRequest {
  productId: string;
  customerId: string;
  sellerId: string;
  orderId: string;
  rating: number;
  comment: string | null;
}

export interface UpdateReviewRequest {
  customerId: string;
  rating: number;
  comment: string | null;
}

export const REVIEW_STATUS: StatusMap<ReviewStatus> = {
  PUBLISHED: { label: 'Publié', tone: 'success' },
  REPORTED: { label: 'Signalé', tone: 'warning' },
  HIDDEN: { label: 'Masqué', tone: 'neutral' },
};
