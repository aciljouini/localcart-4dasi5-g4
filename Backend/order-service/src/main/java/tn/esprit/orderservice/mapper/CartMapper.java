package tn.esprit.orderservice.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.orderservice.dto.response.CartItemResponse;
import tn.esprit.orderservice.dto.response.CartResponse;
import tn.esprit.orderservice.entity.Cart;
import tn.esprit.orderservice.entity.CartItem;

import java.math.BigDecimal;
import java.util.stream.Collectors;

@Component
public class CartMapper {

    public CartResponse toResponse(Cart cart) {
        return CartResponse.builder()
                .id(cart.getId())
                .customerId(cart.getCustomerId())
                .items(cart.getItems().stream()
                        .map(this::toItemResponse)
                        .collect(Collectors.toList()))
                .totalAmount(cart.getTotalAmount())
                .totalItems(cart.getTotalItems())
                .createdAt(cart.getCreatedAt())
                .updatedAt(cart.getUpdatedAt())
                .build();
    }

    public CartItemResponse toItemResponse(CartItem item) {
        return CartItemResponse.builder()
                .id(item.getId())
                .productId(item.getProductId())
                .sellerId(item.getSellerId())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .subtotal(item.getSubtotal())
                .build();
    }

    public CartItem toEntity(String productId, String sellerId, Integer quantity, BigDecimal unitPrice) {
        return CartItem.builder()
                .productId(productId)
                .sellerId(sellerId)
                .quantity(quantity)
                .unitPrice(unitPrice)
                .build();
    }
}
