package tn.esprit.deliveryservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.deliveryservice.dto.*;
import tn.esprit.deliveryservice.entity.*;
import tn.esprit.deliveryservice.exception.ForbiddenException;
import tn.esprit.deliveryservice.exception.ResourceNotFoundException;
import tn.esprit.deliveryservice.repository.DeliveryRepository;
import tn.esprit.deliveryservice.repository.TrackingEventRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DeliveryService {

    private static final int MAX_ATTEMPTS = 3;

    private final DeliveryRepository      deliveryRepository;
    private final TrackingEventRepository trackingEventRepository;
    private final DeliveryZoneService     zoneService;
    private final CourierService          courierService;

    // ── Create ──────────────────────────────────────────────────────────────

    @Transactional
    public DeliveryResponse create(DeliveryRequest request, String userId, String userRoles) {
        // An ADMIN creates the delivery on behalf of the seller chosen in the request
        boolean onBehalf = isAdmin(userRoles) && request.getSellerId() != null && !request.getSellerId().isBlank();
        String sellerId = onBehalf ? request.getSellerId() : userId;
        DeliveryZone zone = zoneService.getOrThrow(request.getZoneId());

        Delivery delivery = Delivery.builder()
                .orderId(request.getOrderId())
                .sellerId(sellerId)
                .customerId(request.getCustomerId())
                .deliveryAddress(request.getDeliveryAddress())
                .zone(zone)
                .status(DeliveryStatus.PENDING)
                .deliveryFee(zone.getFee())
                .attempts(0)
                .createdAt(LocalDateTime.now())
                .build();

        delivery = deliveryRepository.save(delivery);
        recordTracking(delivery, DeliveryStatus.PENDING, "Livraison créée");
        return toResponse(delivery);
    }

    // ── Read ────────────────────────────────────────────────────────────────

    public DeliveryResponse findById(Long id, String userId, String userRoles) {
        Delivery delivery = getOrThrow(id);
        checkParticipant(delivery, userId, userRoles);
        return toResponse(delivery);
    }

    /** Only the deliveries of the order that the user takes part in. */
    public List<DeliveryResponse> findByOrderId(String orderId, String userId, String userRoles) {
        return deliveryRepository.findByOrderId(orderId).stream()
                .filter(d -> isParticipant(d, userId, userRoles))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<DeliveryResponse> findBySeller(String sellerId) {
        return deliveryRepository.findBySellerId(sellerId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<DeliveryResponse> findAll(String userRoles) {
        checkAdmin(userRoles);
        return deliveryRepository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // ── Assign courier ──────────────────────────────────────────────────────

    @Transactional
    public DeliveryResponse assignCourier(Long deliveryId, AssignCourierRequest request,
                                          String userId, String userRoles) {
        Delivery delivery = getOrThrow(deliveryId);
        checkSeller(delivery, userId, userRoles);
        DeliveryStateMachine.validate(delivery.getStatus(), DeliveryStatus.ASSIGNED);

        Courier courier = courierService.getOrThrow(request.getCourierId());
        delivery.setCourier(courier);
        delivery.setStatus(DeliveryStatus.ASSIGNED);
        delivery.setEstimatedAt(request.getEstimatedAt());

        delivery = deliveryRepository.save(delivery);
        recordTracking(delivery, DeliveryStatus.ASSIGNED, "Livreur affecté : " + courier.getName());
        return toResponse(delivery);
    }

    // ── Update status ───────────────────────────────────────────────────────

    @Transactional
    public DeliveryResponse updateStatus(Long deliveryId, StatusUpdateRequest request,
                                         String userId, String userRoles) {
        Delivery delivery = getOrThrow(deliveryId);
        checkSeller(delivery, userId, userRoles);
        DeliveryStatus next = request.getStatus();

        DeliveryStateMachine.validate(delivery.getStatus(), next);

        // Règle : après 3 échecs → RETURNED seulement
        if (next == DeliveryStatus.ASSIGNED && delivery.getStatus() == DeliveryStatus.FAILED) {
            if (delivery.getAttempts() >= MAX_ATTEMPTS) {
                throw new IllegalArgumentException(
                        "Maximum attempts (" + MAX_ATTEMPTS + ") reached. Delivery must be RETURNED.");
            }
            delivery.setAttempts(delivery.getAttempts() + 1);
        }

        if (next == DeliveryStatus.DELIVERED) {
            delivery.setDeliveredAt(LocalDateTime.now());
        }

        delivery.setStatus(next);
        delivery = deliveryRepository.save(delivery);
        recordTracking(delivery, next, request.getNote());
        return toResponse(delivery);
    }

    // ── Tracking history ────────────────────────────────────────────────────

    public TrackingHistoryResponse getTracking(Long deliveryId, String userId, String userRoles) {
        checkParticipant(getOrThrow(deliveryId), userId, userRoles);
        List<TrackingEventResponse> events = trackingEventRepository
                .findByDeliveryIdOrderByCreatedAtAsc(deliveryId)
                .stream()
                .map(this::toEventResponse)
                .collect(Collectors.toList());

        return TrackingHistoryResponse.builder()
                .deliveryId(deliveryId)
                .events(events)
                .build();
    }

    // ── Quote ───────────────────────────────────────────────────────────────

    public QuoteResponse quote(QuoteRequest request) {
        DeliveryZone zone = zoneService.findByCity(request.getCity());
        return QuoteResponse.builder()
                .zone(zone.getName())
                .feePerParcel(zone.getFee())
                .totalFee(zone.getFee() * request.getSellerCount())
                .build();
    }

    // ── Delete ──────────────────────────────────────────────────────────────

    @Transactional
    public void delete(Long id, String userRoles) {
        checkAdmin(userRoles);
        getOrThrow(id);
        trackingEventRepository.deleteAll(
                trackingEventRepository.findByDeliveryIdOrderByCreatedAtAsc(id));
        deliveryRepository.deleteById(id);
    }

    // ── Access rules (X-User-Id / X-User-Roles set by the Gateway) ──────────

    private boolean isAdmin(String userRoles) {
        return userRoles != null && List.of(userRoles.split(",")).contains("ROLE_ADMIN");
    }

    private boolean isParticipant(Delivery d, String userId, String userRoles) {
        return isAdmin(userRoles) || d.getSellerId().equals(userId) || d.getCustomerId().equals(userId);
    }

    private void checkParticipant(Delivery d, String userId, String userRoles) {
        if (!isParticipant(d, userId, userRoles)) {
            throw new ForbiddenException("You do not have access to this delivery");
        }
    }

    private void checkSeller(Delivery d, String userId, String userRoles) {
        if (!isAdmin(userRoles) && !d.getSellerId().equals(userId)) {
            throw new ForbiddenException("Only the seller of this delivery can update it");
        }
    }

    private void checkAdmin(String userRoles) {
        if (!isAdmin(userRoles)) {
            throw new ForbiddenException("Admin role required");
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private Delivery getOrThrow(Long id) {
        return deliveryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + id));
    }

    private void recordTracking(Delivery delivery, DeliveryStatus status, String note) {
        trackingEventRepository.save(TrackingEvent.builder()
                .delivery(delivery)
                .status(status)
                .note(note)
                .createdAt(LocalDateTime.now())
                .build());
    }

    private DeliveryResponse toResponse(Delivery d) {
        return DeliveryResponse.builder()
                .id(d.getId())
                .orderId(d.getOrderId())
                .sellerId(d.getSellerId())
                .customerId(d.getCustomerId())
                .deliveryAddress(d.getDeliveryAddress())
                .zoneId(d.getZone() != null ? d.getZone().getId() : null)
                .zoneName(d.getZone() != null ? d.getZone().getName() : null)
                .courierId(d.getCourier() != null ? d.getCourier().getId() : null)
                .courierName(d.getCourier() != null ? d.getCourier().getName() : null)
                .status(d.getStatus())
                .deliveryFee(d.getDeliveryFee())
                .attempts(d.getAttempts())
                .estimatedAt(d.getEstimatedAt())
                .deliveredAt(d.getDeliveredAt())
                .createdAt(d.getCreatedAt())
                .build();
    }

    private TrackingEventResponse toEventResponse(TrackingEvent e) {
        return TrackingEventResponse.builder()
                .id(e.getId())
                .deliveryId(e.getDelivery().getId())
                .status(e.getStatus())
                .note(e.getNote())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
