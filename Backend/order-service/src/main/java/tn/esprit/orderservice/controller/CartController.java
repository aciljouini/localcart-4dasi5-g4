package tn.esprit.orderservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.orderservice.dto.request.AddToCartRequest;
import tn.esprit.orderservice.dto.response.CartResponse;
import tn.esprit.orderservice.service.CartService;

@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
@Tag(name = "Cart", description = "API de gestion du panier")
public class CartController {

    private final CartService cartService;

    @GetMapping
    @Operation(summary = "Consulter mon panier")
    public ResponseEntity<CartResponse> getCart(
            @RequestHeader("X-User-Id") String userId
    ) {
        return ResponseEntity.ok(cartService.getCart(userId));
    }
  
    @PostMapping("/items")
    @Operation(summary = "Ajouter un produit au panier")
    public ResponseEntity<CartResponse> addToCart(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody AddToCartRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartService.addToCart(userId, request));
    }

    @DeleteMapping("/items/{itemId}")
    @Operation(summary = "Retirer un article du panier")
    public ResponseEntity<Void> removeFromCart(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable Long itemId
    ) {
        cartService.removeFromCart(userId, itemId);
        return ResponseEntity.noContent().build();
    }
}
