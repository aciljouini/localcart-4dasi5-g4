export interface Product {
  id: string;
  sellerId: string;
  name: string;
  description: string | null;
  price: number;
  categoryId: string;
  attributes: Record<string, unknown> | null;
  imageUrls: string[] | null;
  stock: number;
  averageRating: number;
  ratingCount: number;
  active: boolean;
}

export interface ProductRequest {
  sellerId: string;
  name: string;
  description: string | null;
  price: number;
  categoryId: string;
  attributes: Record<string, unknown>;
  imageUrls: string[];
  stock: number;
}

export interface ProductFilter {
  categoryId?: string | null;
  minPrice?: number | null;
  maxPrice?: number | null;
  page?: number;
  size?: number;
}

/** Format PagedModel de Spring Data. */
export interface ProductPage {
  content: Product[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

export interface StockCheck {
  price: number;
  available: boolean;
}
