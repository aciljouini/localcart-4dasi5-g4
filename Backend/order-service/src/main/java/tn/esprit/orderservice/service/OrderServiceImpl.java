package tn.esprit.orderservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderservice.client.CatalogGateway;
import tn.esprit.orderservice.client.CatalogGateway.VerifiedItem;
import tn.esprit.orderservice.dto.request.CreateOrderRequest;
import tn.esprit.orderservice.dto.request.UpdateOrderStatusRequest;
import tn.esprit.orderservice.dto.response.OrderResponse;
import tn.esprit.orderservice.dto.response.PurchaseVerificationResponse;
import tn.esprit.orderservice.entity.*;
import tn.esprit.orderservice.event.OrderEventPublisher;
import tn.esprit.orderservice.exception.BusinessException;
import tn.esprit.orderservice.exception.ResourceNotFoundException;
import tn.esprit.orderservice.mapper.OrderMapper;
import tn.esprit.orderservice.repository.CartRepository;
import tn.esprit.orderservice.repository.OrderRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class OrderServiceImpl implements OrderService {

    private final OrderRepository     orderRepository;
    private final CartRepository      cartRepository;
    private final OrderMapper         orderMapper;
    private final PaymentService      paymentService;
    private final CatalogGateway      catalogGateway;   // remplace CatalogClient direct
    private final OrderEventPublisher eventPublisher;

    // -------------------------------------------------------------------------
    // createOrder : appelle MS2 via CatalogGateway AVANT toute écriture BD
    // -------------------------------------------------------------------------

    @Override
    public OrderResponse createOrder(String customerId, CreateOrderRequest request) {
        log.info("Creating order for customer {}", customerId);

        // 1. Lire le panier (hors transaction d'écriture)
        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Panier introuvable pour le client " + customerId));

        if (cart.getItems().isEmpty()) {
            throw new BusinessException("Le panier est vide, impossible de créer une commande");
        }

        // 2. Vérifier chaque article via MS2 (circuit breaker actif car appel externe)
        //    Lance ProductNotFoundException (404), InsufficientStockException (409)
        //    ou CatalogUnavailableException (503) selon le cas.
        //    Aucune écriture BD à ce stade → panier intact en cas d'échec.
        List<VerifiedItem> verifiedItems = new ArrayList<>();
        for (CartItem cartItem : cart.getItems()) {
            VerifiedItem vi = catalogGateway.verifyItem(
                    cartItem.getProductId(),
                    cartItem.getQuantity()
            );
            verifiedItems.add(vi);
        }

        // 3. Tous les appels MS2 ont réussi → persister la commande
        return persistOrder(customerId, request, verifiedItems, cart);
    }

    private OrderResponse persistOrder(String customerId,
                                       CreateOrderRequest request,
                                       List<VerifiedItem> verifiedItems,
                                       Cart cart) {
        Order order = Order.builder()
                .customerId(customerId)
                .deliveryAddress(request.getDeliveryAddress())
                .status(OrderStatus.PENDING_PAYMENT)
                .build();

        for (VerifiedItem vi : verifiedItems) {
            order.addItem(OrderItem.builder()
                    .productId(vi.productId())
                    .sellerId(vi.sellerId())
                    .quantity(vi.quantity())
                    .unitPrice(vi.unitPrice())
                    .build());
        }

        order.updateTotalAmount();
        Order saved = orderRepository.save(order);

        cart.clear();
        cartRepository.save(cart);

        log.info("Order {} created (PENDING_PAYMENT) for customer {} — total={}",
                saved.getId(), customerId, saved.getTotalAmount());

        return orderMapper.toResponse(saved);
    }

    // -------------------------------------------------------------------------
    // Lecture
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId, String userId, String userRoles) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));
        OrderAccess.checkParticipant(order, userId, userRoles);
        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByCustomer(String customerId) {
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)
                .stream()
                .map(orderMapper::toResponse)
                .collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // Mise à jour statut
    // -------------------------------------------------------------------------

    @Override
    public OrderResponse updateOrderStatus(Long orderId, UpdateOrderStatusRequest request,
                                           String userId, String userRoles) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));
        OrderAccess.checkSeller(order, userId, userRoles);

        OrderStatus current = order.getStatus();
        OrderStatus next    = request.getStatus();

        validateStatusTransition(current, next);
        order.setStatus(next);

        switch (next) {
            case SHIPPED -> {
                order.setShippedAt(LocalDateTime.now());
                eventPublisher.publishOrderShipped(order);
            }
            case DELIVERED -> order.setDeliveredAt(LocalDateTime.now());
            case CANCELLED -> {
                order.setCancelledAt(LocalDateTime.now());
                if (request.getReason() != null) order.setCancellationReason(request.getReason());
                eventPublisher.publishOrderCancelled(order,
                        request.getReason() != null ? request.getReason() : "Annulé");
            }
            default -> { /* PENDING_PAYMENT et CONFIRMED gérés par /pay */ }
        }

        log.info("Order {} status: {} → {}", orderId, current, next);
        return orderMapper.toResponse(orderRepository.save(order));
    }

    @Override
    public void cancelOrder(Long orderId, String reason, String userId, String userRoles) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));
        OrderAccess.checkParticipant(order, userId, userRoles);

        if (!order.canBeCancelled()) {
            throw new BusinessException(
                    "La commande en statut " + order.getStatus() + " ne peut pas être annulée");
        }

        if (order.getPayment() != null
                && order.getPayment().getStatus() == PaymentStatus.COMPLETED) {
            log.info("Order {} — payment completed, triggering refund", orderId);
            paymentService.refundPayment(orderId, reason);
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancellationReason(reason);
        orderRepository.save(order);
        eventPublisher.publishOrderCancelled(order, reason);
        log.info("Order {} cancelled", orderId);
    }

    // -------------------------------------------------------------------------
    // Vérification achat (MS6)
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public PurchaseVerificationResponse verifyPurchase(String customerId, String productId) {
        Optional<Order> opt = orderRepository
                .findFirstPurchaseByCustomerAndProduct(customerId, productId);

        if (opt.isEmpty()) {
            return PurchaseVerificationResponse.builder().hasPurchased(false).build();
        }

        Order order = opt.get();
        String sellerId = order.getItems().stream()
                .filter(i -> i.getProductId().equals(productId))
                .map(OrderItem::getSellerId)
                .findFirst()
                .orElse(null);

        return PurchaseVerificationResponse.builder()
                .hasPurchased(true)
                .orderId(order.getId())
                .sellerId(sellerId)
                .build();
    }

    // -------------------------------------------------------------------------
    // Machine à états
    // -------------------------------------------------------------------------

    private void validateStatusTransition(OrderStatus current, OrderStatus next) {
        boolean valid = switch (current) {
            case PENDING_PAYMENT -> next == OrderStatus.CANCELLED;
            case CONFIRMED       -> next == OrderStatus.SHIPPED || next == OrderStatus.CANCELLED;
            case SHIPPED         -> next == OrderStatus.DELIVERED;
            case CREATED, DELIVERED, CANCELLED -> false;
        };

        if (!valid) {
            throw new BusinessException(
                    String.format("Transition invalide : %s → %s", current, next));
        }
    }
}
