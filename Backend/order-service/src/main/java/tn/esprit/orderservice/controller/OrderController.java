package tn.esprit.orderservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
import tn.esprit.orderservice.dto.response.PurchaseVerificationResponse;
import tn.esprit.orderservice.service.OrderService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Orders", description = "Gestion des commandes")
public class OrderController {

    private final OrderService orderService;

    // ------------------------------------------------------------------
    // POST /orders
    // ------------------------------------------------------------------
    @PostMapping
    @Operation(
        summary = "Créer une commande",
        description = """
            Crée une commande à partir du panier du client.
            Appelle MS2 (catalog-service) pour vérifier le stock et récupérer
            le prix officiel de chaque article avant de persister la commande.
            La commande est créée directement en PENDING_PAYMENT.
            Le panier est vidé après création réussie.
            """
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Commande créée"),
        @ApiResponse(responseCode = "404", description = "Produit inconnu dans le catalogue",
                     content = @Content(schema = @Schema(implementation = Map.class))),
        @ApiResponse(responseCode = "409", description = "Stock insuffisant ou panier vide",
                     content = @Content(schema = @Schema(implementation = Map.class))),
        @ApiResponse(responseCode = "503", description = "Catalogue indisponible",
                     content = @Content(schema = @Schema(implementation = Map.class)))
    })
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody CreateOrderRequest request) {
        log.info("POST /orders — customer={}", userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createOrder(userId, request));
    }

    // ------------------------------------------------------------------
    // GET /orders/{id}
    // ------------------------------------------------------------------
    @GetMapping("/{id}")
    @Operation(summary = "Récupérer une commande par ID")
    public ResponseEntity<OrderResponse> getOrderById(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id, userId, userRoles));
    }

    // ------------------------------------------------------------------
    // GET /orders
    // ------------------------------------------------------------------
    @GetMapping
    @Operation(summary = "Lister mes commandes")
    public ResponseEntity<List<OrderResponse>> getOrdersByCustomer(
            @RequestHeader("X-User-Id") String userId) {
        return ResponseEntity.ok(orderService.getOrdersByCustomer(userId));
    }

    // ------------------------------------------------------------------
    // PUT /orders/{id}/status
    // ------------------------------------------------------------------
    @PutMapping("/{id}/status")
    @Operation(
        summary = "Mettre à jour le statut",
        description = """
            Transitions autorisées via cet endpoint :
            - PENDING_PAYMENT → CANCELLED
            - CONFIRMED → SHIPPED ou CANCELLED
            - SHIPPED → DELIVERED
            La transition PENDING_PAYMENT → CONFIRMED est réservée à POST /orders/{id}/pay.
            """
    )
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        log.info("PUT /orders/{}/status — {}", id, request.getStatus());
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request, userId, userRoles));
    }

    // ------------------------------------------------------------------
    // POST /orders/{id}/cancel
    // ------------------------------------------------------------------
    @PostMapping("/{id}/cancel")
    @Operation(
        summary = "Annuler une commande",
        description = "Annule une commande en PENDING_PAYMENT ou CONFIRMED. " +
                      "Si un paiement COMPLETED existe, le remboursement est déclenché automatiquement."
    )
    public ResponseEntity<Void> cancelOrder(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = (body != null && body.get("reason") != null)
                ? body.get("reason")
                : "Annulation demandée par le client";
        log.info("POST /orders/{}/cancel — reason={}", id, reason);
        orderService.cancelOrder(id, reason, userId, userRoles);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------
    // GET /orders/verify — utilisé par MS6 (Avis)
    // ------------------------------------------------------------------
    @GetMapping("/verify")
    @Operation(
        summary = "Vérifier qu'un client a acheté un produit",
        description = """
            Utilisé par MS6 (Avis) pour vérifier l'éligibilité à laisser un avis.
            Seules les commandes en statut CONFIRMED, SHIPPED ou DELIVERED comptent.
            CONFIRMED n'est atteint que par un paiement réussi.
            Retourne hasPurchased, orderId et sellerId si l'achat est confirmé.
            """
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200",
                     description = "hasPurchased=true  → inclut orderId et sellerId\n" +
                                   "hasPurchased=false → orderId et sellerId absents")
    })
    public ResponseEntity<PurchaseVerificationResponse> verifyPurchase(
            @Parameter(description = "ID du client (String, ex: customer-1)")
            @RequestParam String customerId,
            @Parameter(description = "ID du produit (String, ex: prod-abc)")
            @RequestParam String productId) {
        log.info("GET /orders/verify — customerId={}, productId={}", customerId, productId);
        return ResponseEntity.ok(orderService.verifyPurchase(customerId, productId));
    }
}
