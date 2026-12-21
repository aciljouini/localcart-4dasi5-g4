package tn.esprit.orderservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderservice.dto.request.AddToCartRequest;
import tn.esprit.orderservice.dto.response.CartResponse;
import tn.esprit.orderservice.entity.Cart;
import tn.esprit.orderservice.entity.CartItem;
import tn.esprit.orderservice.exception.ResourceNotFoundException;
import tn.esprit.orderservice.mapper.CartMapper;
import tn.esprit.orderservice.repository.CartRepository;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final CartMapper cartMapper;

    @Override
    @Transactional(readOnly = true)
    public CartResponse getCart(String customerId) {
        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseGet(() -> createNewCart(customerId));
        return cartMapper.toResponse(cart);
    }

    @Override
    public CartResponse addToCart(String customerId, AddToCartRequest request) {
        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseGet(() -> createNewCart(customerId));

        CartItem item = cartMapper.toEntity(
                request.getProductId(),
                request.getSellerId(),
                request.getQuantity(),
                request.getUnitPrice()
        );

        cart.addItem(item);
        Cart savedCart = cartRepository.save(cart);
        log.info("Product {} added to cart for customer {}", request.getProductId(), customerId);

        return cartMapper.toResponse(savedCart);
    }

    @Override
    public void removeFromCart(String customerId, Long cartItemId) {
        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Panier introuvable pour le client " + customerId));

        CartItem itemToRemove = cart.getItems().stream()
                .filter(item -> item.getId().equals(cartItemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Article introuvable dans le panier : " + cartItemId));

        cart.removeItem(itemToRemove);
        cartRepository.save(cart);
        log.info("Cart item {} removed for customer {}", cartItemId, customerId);
    }

    @Override
    public void clearCart(String customerId) {
        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Panier introuvable pour le client " + customerId));

        cart.clear();
        cartRepository.save(cart);
        log.info("Cart cleared for customer {}", customerId);
    }

    private Cart createNewCart(String customerId) {
        Cart cart = Cart.builder()
                .customerId(customerId)
                .build();
        return cartRepository.save(cart);
    }
}
