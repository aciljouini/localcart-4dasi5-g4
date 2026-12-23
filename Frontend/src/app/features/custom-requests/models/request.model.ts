import { StatusMap } from '../../../shared/ui/badge';

export type RequestStatus = 'OPEN' | 'QUOTED' | 'ACCEPTED' | 'COMPLETED' | 'CANCELLED' | 'EXPIRED';

export interface RequestAttachment {
  id: number;
  fileUrl: string;
  fileName: string;
  uploadedAt: string;
}

export interface CustomRequest {
  id: number;
  customerId: string;
  title: string;
  description: string;
  budget: number | null;
  desiredDate: string | null;
  status: RequestStatus;
  acceptedQuoteId: number | null;
  orderId: number | null;
  createdAt: string;
  updatedAt: string | null;
  attachments: RequestAttachment[] | null;
  quotesCount: number | null;
}

export interface CreateRequest {
  title: string;
  description: string;
  budget: number | null;
  desiredDate: string | null;
  attachmentUrls: string[];
}

/** Un champ null ou absent est ignoré par le backend : il garde sa valeur actuelle. */
export interface UpdateRequest {
  title?: string;
  description?: string;
  budget?: number | null;
  desiredDate?: string | null;
}

/** Format Page de Spring Data (Spring Boot 3.2). */
export interface RequestPage {
  content: CustomRequest[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export const REQUEST_STATUS: StatusMap<RequestStatus> = {
  OPEN: { label: 'Ouverte', tone: 'info' },
  QUOTED: { label: 'Devis reçus', tone: 'warning' },
  ACCEPTED: { label: 'Devis accepté', tone: 'success' },
  COMPLETED: { label: 'Terminée', tone: 'success' },
  CANCELLED: { label: 'Annulée', tone: 'danger' },
  EXPIRED: { label: 'Expirée', tone: 'neutral' },
};
