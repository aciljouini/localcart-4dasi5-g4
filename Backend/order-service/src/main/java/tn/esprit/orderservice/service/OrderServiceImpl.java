package tn.esprit.orderservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderservice.dto.request.CreateOrderRequest;
import tn.esprit.orderservice.dto.request.UpdateOrderStatusRequest;
import tn.esprit.orderservice.dto.response.OrderResponse;
import tn.esprit.orderservice.entity.*;
import tn.esprit.orderservice.exception.BusinessException;
import tn.esprit.orderservice.exception.ResourceNotFoundException;
import tn.esprit.orderservice.mapper.OrderMapper;
import tn.esprit.orderservice.repository.CartRepository;
import tn.esprit.orderservice.repository.OrderRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Implémentation du service de gestion des commandes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final OrderMapper orderMapper;
    private final PaymentService paymentService;

    @Override
    public OrderResponse createOrder(CreateOrderRequest request) {
        log.info("Creating order for customer {}", request.getCustomerId());

        // 1. Récupérer le panier du client
        Cart cart = cartRepository.findByCustomerId(request.getCustomerId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Panier introuvable pour le client " + request.getCustomerId()));

        // 2. Vérifier que le panier n'est pas vide
        if (cart.getItems().isEmpty()) {
            throw new BusinessException("Le panier est vide, impossible de créer une commande");
        }

        // 3. Créer la commande
        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .deliveryAddress(request.getDeliveryAddress())
                .status(OrderStatus.CREATED)
                .build();

        // 4. Convertir les CartItems en OrderItems
        List<OrderItem> orderItems = cart.getItems().stream()
                .map(cartItem -> OrderItem.builder()
                        .productId(cartItem.getProductId())
                        .sellerId(cartItem.getSellerId())
                        .quantity(cartItem.getQuantity())
                        .unitPrice(cartItem.getUnitPrice())
                        .build())
                .collect(Collectors.toList());

        // 5. Ajouter les items à la commande et calculer le total
        orderItems.forEach(order::addItem);
        order.updateTotalAmount();

        // 6. Sauvegarder la commande
        Order savedOrder = orderRepository.save(order);

        // 7. Vider le panier (UX : panier libéré même si commande pas encore payée)
        cart.clear();
        cartRepository.save(cart);

        log.info("Order {} created successfully for customer {} with {} items, total amount: {}",
                savedOrder.getId(), request.getCustomerId(), savedOrder.getItems().size(), savedOrder.getTotalAmount());

        return orderMapper.toResponse(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {
        log.debug("Fetching order {}", orderId);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));
        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByCustomer(Long customerId) {
        log.debug("Fetching orders for customer {}", customerId);
        List<Order> orders = orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
        return orders.stream()
                .map(orderMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public OrderResponse updateOrderStatus(Long orderId, UpdateOrderStatusRequest request) {
        log.info("Updating order {} status to {}", orderId, request.getStatus());

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.getStatus();

        // Vérifier que la transition est valide
        validateStatusTransition(currentStatus, newStatus);

        // Appliquer le changement de statut
        order.setStatus(newStatus);

        // Mettre à jour les timestamps selon le nouveau statut
        switch (newStatus) {
            case PENDING_PAYMENT -> {
                // Transition CREATED → PENDING_PAYMENT (déclenchée par l'appel /pay en Phase B)
            }
            case CONFIRMED -> order.setConfirmedAt(LocalDateTime.now());
            case SHIPPED -> order.setShippedAt(LocalDateTime.now());
            case DELIVERED -> order.setDeliveredAt(LocalDateTime.now());
            case CANCELLED -> {
                order.setCancelledAt(LocalDateTime.now());
                if (request.getReason() != null) {
                    order.setCancellationReason(request.getReason());
                }
            }
        }

        Order updatedOrder = orderRepository.save(order);
        log.info("Order {} status updated from {} to {}", orderId, currentStatus, newStatus);

        return orderMapper.toResponse(updatedOrder);
    }

    @Override
    public void cancelOrder(Long orderId, String reason) {
        log.info("Cancelling order {} with reason: {}", orderId, reason);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));

        // Vérifier que la commande peut être annulée
        if (!order.canBeCancelled()) {
            throw new BusinessException(
                    "La commande avec le statut " + order.getStatus() + " ne peut pas être annulée");
        }

        // Phase B : Si Payment existe et status=COMPLETED → déclencher refund
        if (order.getPayment() != null && 
            order.getPayment().getStatus() == tn.esprit.orderservice.entity.PaymentStatus.COMPLETED) {
            log.info("Order {} has completed payment, triggering refund", orderId);
            paymentService.refundPayment(orderId, reason);
        }

        // Changer le statut de la commande
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancellationReason(reason);

        orderRepository.save(order);
        log.info("Order {} cancelled successfully", orderId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasCustomerPurchasedProduct(Long customerId, Long productId) {
        log.debug("Checking if customer {} has purchased product {}", customerId, productId);
        return orderRepository.hasCustomerPurchasedProduct(customerId, productId);
    }

    /**
     * Valide qu'une transition de statut est autorisée.
     * Transitions valides :
     * - CREATED → PENDING_PAYMENT
     * - PENDING_PAYMENT → CONFIRMED ou CANCELLED
     * - CONFIRMED → SHIPPED ou CANCELLED
     * - SHIPPED → DELIVERED
     *
     * @param currentStatus statut actuel
     * @param newStatus nouveau statut souhaité
     * @throws BusinessException si la transition est invalide
     */
    private void validateStatusTransition(OrderStatus currentStatus, OrderStatus newStatus) {
        boolean isValid = switch (currentStatus) {
            case CREATED -> newStatus == OrderStatus.PENDING_PAYMENT || newStatus == OrderStatus.CANCELLED;
            case PENDING_PAYMENT -> newStatus == OrderStatus.CONFIRMED || newStatus == OrderStatus.CANCELLED;
            case CONFIRMED -> newStatus == OrderStatus.SHIPPED || newStatus == OrderStatus.CANCELLED;
            case SHIPPED -> newStatus == OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED -> false; // États terminaux
        };

        if (!isValid) {
            throw new BusinessException(
                    String.format("Transition invalide : %s → %s", currentStatus, newStatus));
        }
    }
}
