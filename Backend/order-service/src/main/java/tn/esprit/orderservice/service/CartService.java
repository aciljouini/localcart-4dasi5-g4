package tn.esprit.orderservice.service;

import tn.esprit.orderservice.dto.request.AddToCartRequest;
import tn.esprit.orderservice.dto.response.CartResponse;

public interface CartService {
    CartResponse getCart(Long customerId);
    CartResponse addToCart(Long customerId, AddToCartRequest request);
    void removeFromCart(Long customerId, Long cartItemId);
    void clearCart(Long customerId);
}
