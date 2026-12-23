package tn.esprit.deliveryservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.deliveryservice.dto.*;
import tn.esprit.deliveryservice.service.DeliveryService;

import java.util.List;

@RestController
@RequestMapping("/deliveries")
@RequiredArgsConstructor
public class DeliveryController {

    private final DeliveryService deliveryService;

    // ── Create ──────────────────────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<DeliveryResponse> create(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @Valid @RequestBody DeliveryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(deliveryService.create(request, userId, userRoles));
    }

    // ── Read ────────────────────────────────────────────────────────────────

    /** GET /deliveries — all (ADMIN) */
    @GetMapping
    public ResponseEntity<List<DeliveryResponse>> findAll(
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles) {
        return ResponseEntity.ok(deliveryService.findAll(userRoles));
    }

    /** GET /deliveries/{id} — its CUSTOMER, its SELLER, ADMIN */
    @GetMapping("/{id}")
    public ResponseEntity<DeliveryResponse> findById(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id) {
        return ResponseEntity.ok(deliveryService.findById(id, userId, userRoles));
    }

    /** GET /deliveries/order/{orderId} — CUSTOMER, SELLER, ADMIN */
    @GetMapping("/order/{orderId}")
    public ResponseEntity<List<DeliveryResponse>> findByOrder(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable String orderId) {
        return ResponseEntity.ok(deliveryService.findByOrderId(orderId, userId, userRoles));
    }

    /** GET /deliveries/seller — SELLER sees their own deliveries */
    @GetMapping("/seller")
    public ResponseEntity<List<DeliveryResponse>> findBySeller(
            @RequestHeader("X-User-Id") String userId) {
        return ResponseEntity.ok(deliveryService.findBySeller(userId));
    }

    /** GET /deliveries/{id}/tracking — tracking history */
    @GetMapping("/{id}/tracking")
    public ResponseEntity<TrackingHistoryResponse> tracking(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id) {
        return ResponseEntity.ok(deliveryService.getTracking(id, userId, userRoles));
    }

    // ── Assign courier ──────────────────────────────────────────────────────

    /** PUT /deliveries/{id}/assign — its SELLER, ADMIN */
    @PutMapping("/{id}/assign")
    public ResponseEntity<DeliveryResponse> assign(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id,
            @Valid @RequestBody AssignCourierRequest request) {
        return ResponseEntity.ok(deliveryService.assignCourier(id, request, userId, userRoles));
    }

    // ── Update status ───────────────────────────────────────────────────────

    /** PUT /deliveries/{id}/status — its SELLER, ADMIN */
    @PutMapping("/{id}/status")
    public ResponseEntity<DeliveryResponse> updateStatus(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(deliveryService.updateStatus(id, request, userId, userRoles));
    }

    // ── Quote ───────────────────────────────────────────────────────────────

    /** POST /deliveries/quote */
    @PostMapping("/quote")
    public ResponseEntity<QuoteResponse> quote(@Valid @RequestBody QuoteRequest request) {
        return ResponseEntity.ok(deliveryService.quote(request));
    }

    // ── Delete ──────────────────────────────────────────────────────────────

    /** DELETE /deliveries/{id} — ADMIN */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PathVariable Long id) {
        deliveryService.delete(id, userRoles);
        return ResponseEntity.noContent().build();
    }
}
