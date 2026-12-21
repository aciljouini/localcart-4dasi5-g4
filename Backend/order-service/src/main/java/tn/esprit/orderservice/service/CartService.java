package tn.esprit.orderservice.service;

import tn.esprit.orderservice.dto.request.AddToCartRequest;
import tn.esprit.orderservice.dto.response.CartResponse;

public interface CartService {
    CartResponse getCart(String customerId);
    CartResponse addToCart(String customerId, AddToCartRequest request);
    void removeFromCart(String customerId, Long cartItemId);
    void clearCart(String customerId);
}
