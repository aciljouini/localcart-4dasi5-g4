export interface CartItem {
  id: number;
  productId: string;
  sellerId: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface Cart {
  id: number | null;
  customerId: string;
  items: CartItem[];
  totalAmount: number;
  totalItems: number;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface AddToCartRequest {
  customerId: string;
  productId: string;
  sellerId: string;
  quantity: number;
  unitPrice: number;
}
