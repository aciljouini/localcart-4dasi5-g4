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
import tn.esprit.orderservice.dto.request.PaymentRequest;
import tn.esprit.orderservice.dto.request.RefundRequest;
import tn.esprit.orderservice.dto.response.PaymentResponse;
import tn.esprit.orderservice.service.PaymentService;

/**
 * Contrôleur REST pour la gestion des paiements.
 */
@RestController
@RequestMapping("/orders/{orderId}")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payments", description = "API de gestion des paiements")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/pay")
    @Operation(
            summary = "Traiter le paiement d'une commande",
            description = "Traite le paiement d'une commande. Idempotent : ne retraite pas si déjà COMPLETED. " +
                          "Change automatiquement Order.status à CONFIRMED si paiement réussi."
    )
    public ResponseEntity<PaymentResponse> processPayment(
            @RequestHeader("X-User-Id") String userId,
            @Parameter(description = "ID de la commande") @PathVariable Long orderId,
            @Valid @RequestBody PaymentRequest request) {
        log.info("POST /orders/{}/pay - Processing payment with method {}", orderId, request.getMethod());
        PaymentResponse response = paymentService.processPayment(orderId, request, userId);
        
        // Retourner 201 si nouveau paiement créé, 200 si paiement existant retourné (idempotence)
        HttpStatus status = response.getStatus().name().equals("PENDING") || 
                           response.getStatus().name().equals("COMPLETED") 
                           ? HttpStatus.OK : HttpStatus.CREATED;
        
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/payment")
    @Operation(
            summary = "Récupérer le paiement d'une commande",
            description = "Retourne les détails du paiement associé à une commande"
    )
    public ResponseEntity<PaymentResponse> getPayment(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @Parameter(description = "ID de la commande") @PathVariable Long orderId) {
        log.info("GET /orders/{}/payment - Fetching payment", orderId);
        PaymentResponse response = paymentService.getPaymentByOrderId(orderId, userId, userRoles);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refund")
    @Operation(
            summary = "Rembourser un paiement",
            description = "Rembourse un paiement COMPLETED. Change Payment.status à REFUNDED."
    )
    public ResponseEntity<Void> refundPayment(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @Parameter(description = "ID de la commande") @PathVariable Long orderId,
            @Valid @RequestBody RefundRequest request) {
        log.info("POST /orders/{}/refund - Refunding payment: {}", orderId, request.getReason());
        paymentService.refundPayment(orderId, request.getReason(), userId, userRoles);
        return ResponseEntity.noContent().build();
    }
}
