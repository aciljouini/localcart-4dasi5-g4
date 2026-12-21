package tn.esprit.orderservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.orderservice.dto.request.CreateOrderRequest;
import tn.esprit.orderservice.dto.request.UpdateOrderStatusRequest;
import tn.esprit.orderservice.dto.response.OrderResponse;
import tn.esprit.orderservice.service.OrderService;

import java.util.List;
import java.util.Map;

/**
 * Contrôleur REST pour la gestion des commandes.
 */
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Orders", description = "API de gestion des commandes")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @Operation(
            summary = "Créer une commande",
            description = "Crée une commande à partir du panier du client. Vide le panier après création."
    )
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        log.info("POST /orders - Creating order for customer {}", request.getCustomerId());
        OrderResponse response = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Récupérer une commande par ID",
            description = "Retourne les détails complets d'une commande"
    )
    public ResponseEntity<OrderResponse> getOrderById(
            @Parameter(description = "ID de la commande") @PathVariable Long id) {
        log.info("GET /orders/{} - Fetching order", id);
        OrderResponse response = orderService.getOrderById(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    @Operation(
            summary = "Récupérer les commandes d'un client",
            description = "Retourne toutes les commandes d'un client, triées par date de création décroissante"
    )
    public ResponseEntity<List<OrderResponse>> getOrdersByCustomer(
            @Parameter(description = "ID du client") @RequestParam Long customerId) {
        log.info("GET /orders?customerId={} - Fetching orders", customerId);
        List<OrderResponse> responses = orderService.getOrdersByCustomer(customerId);
        return ResponseEntity.ok(responses);
    }

    @PutMapping("/{id}/status")
    @Operation(
            summary = "Mettre à jour le statut d'une commande",
            description = "Change le statut d'une commande (transitions valides uniquement). Utilisé par les vendeurs pour passer à SHIPPED ou DELIVERED."
    )
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @Parameter(description = "ID de la commande") @PathVariable Long id,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        log.info("PUT /orders/{}/status - Updating status to {}", id, request.getStatus());
        OrderResponse response = orderService.updateOrderStatus(id, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/cancel")
    @Operation(
            summary = "Annuler une commande",
            description = "Annule une commande (statuts CREATED, PENDING_PAYMENT ou CONFIRMED uniquement)"
    )
    public ResponseEntity<Void> cancelOrder(
            @Parameter(description = "ID de la commande") @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : "Annulation demandée par le client";
        log.info("POST /orders/{}/cancel - Cancelling order with reason: {}", id, reason);
        orderService.cancelOrder(id, reason);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/verify")
    @Operation(
            summary = "Vérifier qu'un client a acheté un produit",
            description = "Vérifie si un client a déjà acheté un produit (commandes CONFIRMED, SHIPPED ou DELIVERED). Utilisé par MS6 (Avis)."
    )
    public ResponseEntity<Map<String, Boolean>> verifyPurchase(
            @Parameter(description = "ID du client") @RequestParam Long customerId,
            @Parameter(description = "ID du produit") @RequestParam Long productId) {
        log.info("GET /orders/verify?customerId={}&productId={}", customerId, productId);
        boolean hasPurchased = orderService.hasCustomerPurchasedProduct(customerId, productId);
        return ResponseEntity.ok(Map.of("hasPurchased", hasPurchased));
    }
}
