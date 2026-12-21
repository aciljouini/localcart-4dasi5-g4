package tn.esprit.orderservice.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderservice.client.CatalogClient;
import tn.esprit.orderservice.client.dto.ProductDto;
import tn.esprit.orderservice.client.dto.StockCheckRequest;
import tn.esprit.orderservice.client.dto.StockCheckResponse;
import tn.esprit.orderservice.dto.request.CreateOrderRequest;
import tn.esprit.orderservice.dto.request.UpdateOrderStatusRequest;
import tn.esprit.orderservice.dto.response.OrderResponse;
import tn.esprit.orderservice.dto.response.PurchaseVerificationResponse;
import tn.esprit.orderservice.entity.*;
import tn.esprit.orderservice.exception.BusinessException;
import tn.esprit.orderservice.exception.CatalogServiceException;
import tn.esprit.orderservice.exception.ResourceNotFoundException;
import tn.esprit.orderservice.event.OrderEventPublisher;
import tn.esprit.orderservice.mapper.OrderMapper;
import tn.esprit.orderservice.repository.CartRepository;
import tn.esprit.orderservice.repository.OrderRepository;

import java.math.BigDecimal;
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

    private static final String CATALOG_CB = "catalogService";

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final OrderMapper orderMapper;
    private final PaymentService paymentService;
    private final CatalogClient catalogClient;
    private final OrderEventPublisher eventPublisher;

    // -------------------------------------------------------------------------
    // createOrder : appelle MS2 AVANT d'ouvrir la transaction d'écriture
    // -------------------------------------------------------------------------

    /**
     * Crée une commande à partir du panier.
     *
     * Ordre des opérations :
     *  1. Lecture du panier (hors transaction d'écriture)
     *  2. Pour chaque CartItem :
     *       a. GET /products/{id}       → récupérer sellerId depuis MS2
     *       b. POST /products/{id}/stock/check → valider stock + prix depuis MS2
     *  3. Si tous les appels MS2 réussissent → ouvrir transaction, persister Order
     *  4. Vider le panier dans la même transaction
     *
     * Codes retour métier :
     *  - MS2 down       → 503 (CatalogUnavailableException propagée, panier intact)
     *  - Produit 404    → 404 (ProductNotFoundException, panier intact)
     *  - Stock 409      → 409 (InsufficientStockException, panier intact)
     */
    @Override
    public OrderResponse createOrder(CreateOrderRequest request) {
        log.info("Creating order for customer {}", request.getCustomerId());

        // 1. Lire le panier (lecture seule, hors transaction d'écriture)
        Cart cart = cartRepository.findByCustomerId(request.getCustomerId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Panier introuvable pour le client " + request.getCustomerId()));

        if (cart.getItems().isEmpty()) {
            throw new BusinessException("Le panier est vide, impossible de créer une commande");
        }

        // 2. Appeler MS2 pour chaque item (hors transaction BD)
        List<VerifiedItem> verifiedItems = new ArrayList<>();
        for (CartItem cartItem : cart.getItems()) {
            VerifiedItem vi = callCatalogForItem(cartItem);   // lance 404/409/503 si besoin
            verifiedItems.add(vi);
        }

        // 3. Tous les appels MS2 ont réussi → persister la commande
        return persistOrder(request, verifiedItems, cart);
    }

    /**
     * Appelle MS2 pour un article du panier (circuit breaker Resilience4j).
     * Hors transaction BD : si MS2 échoue, rien n'est écrit.
     */
    @CircuitBreaker(name = CATALOG_CB, fallbackMethod = "catalogFallback")
    private VerifiedItem callCatalogForItem(CartItem cartItem) {
        // a. Récupérer le sellerId depuis MS2 (stock/check ne le retourne pas)
        ProductDto product = catalogClient.getProductById(cartItem.getProductId());
        String sellerId = product.getSellerId();

        // b. Vérifier le stock et récupérer le prix officiel
        StockCheckResponse stockCheck = catalogClient.checkStock(
                cartItem.getProductId(),
                new StockCheckRequest(cartItem.getQuantity())
        );

        log.info("MS2 OK for product {}: price={}, sellerId={}",
                cartItem.getProductId(), stockCheck.getPrice(), sellerId);

        return new VerifiedItem(
                cartItem.getProductId(),
                sellerId,
                cartItem.getQuantity(),
                stockCheck.getPrice()   // prix officiel de MS2, pas celui du client
        );
    }

    /**
     * Fallback activé quand le circuit est ouvert ou qu'une exception non-métier survient.
     * Les exceptions ProductNotFoundException et InsufficientStockException passent
     * directement (elles ne comptent pas comme une panne).
     */
    @SuppressWarnings("unused")
    private VerifiedItem catalogFallback(CartItem cartItem, Throwable t) {
        // Laisser passer les exceptions métier : elles ne sont pas des pannes
        if (t instanceof CatalogServiceException.ProductNotFoundException
                || t instanceof CatalogServiceException.InsufficientStockException) {
            if (t instanceof RuntimeException re) throw re;
        }
        log.error("Catalog service unavailable for product {}: {}", cartItem.getProductId(), t.getMessage());
        throw new CatalogServiceException.CatalogUnavailableException(
                "Le service catalogue est indisponible. Veuillez réessayer plus tard.");
    }

    /** Persiste la commande une fois tous les appels MS2 réussis. */
    private OrderResponse persistOrder(CreateOrderRequest request,
                                       List<VerifiedItem> verifiedItems,
                                       Cart cart) {
        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .deliveryAddress(request.getDeliveryAddress())
                .status(OrderStatus.PENDING_PAYMENT)   // directement PENDING_PAYMENT
                .build();

        for (VerifiedItem vi : verifiedItems) {
            OrderItem item = OrderItem.builder()
                    .productId(vi.productId())
                    .sellerId(vi.sellerId())
                    .quantity(vi.quantity())
                    .unitPrice(vi.unitPrice())
                    .build();
            order.addItem(item);
        }

        order.updateTotalAmount();
        Order saved = orderRepository.save(order);

        // Vider le panier dans la même transaction
        cart.clear();
        cartRepository.save(cart);

        log.info("Order {} created (PENDING_PAYMENT) for customer {} — total={}",
                saved.getId(), request.getCustomerId(), saved.getTotalAmount());

        return orderMapper.toResponse(saved);
    }

    // -------------------------------------------------------------------------
    // Lecture
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));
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
    public OrderResponse updateOrderStatus(Long orderId, UpdateOrderStatusRequest request) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));

        OrderStatus current = order.getStatus();
        OrderStatus next = request.getStatus();

        validateStatusTransition(current, next);
        order.setStatus(next);

        switch (next) {
            case SHIPPED    -> {
                order.setShippedAt(LocalDateTime.now());
                // Outbox : OrderShipped
                eventPublisher.publishOrderShipped(order);
            }
            case DELIVERED  -> order.setDeliveredAt(LocalDateTime.now());
            case CANCELLED  -> {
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
    public void cancelOrder(Long orderId, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));

        if (!order.canBeCancelled()) {
            throw new BusinessException(
                    "La commande en statut " + order.getStatus() + " ne peut pas être annulée");
        }

        // Remboursement automatique si paiement complété
        if (order.getPayment() != null
                && order.getPayment().getStatus() == PaymentStatus.COMPLETED) {
            log.info("Order {} — payment completed, triggering refund", orderId);
            paymentService.refundPayment(orderId, reason);
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancellationReason(reason);
        orderRepository.save(order);
        // Outbox : OrderCancelled (MS2 en a besoin pour remettre le stock)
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
            return PurchaseVerificationResponse.builder()
                    .hasPurchased(false)
                    .build();
        }

        Order order = opt.get();
        // Récupérer le sellerId pour ce produit dans la commande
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
            // PENDING_PAYMENT → CONFIRMED interdit ici : réservé à /pay
            case PENDING_PAYMENT -> next == OrderStatus.CANCELLED;
            case CONFIRMED       -> next == OrderStatus.SHIPPED   || next == OrderStatus.CANCELLED;
            case SHIPPED         -> next == OrderStatus.DELIVERED;
            case CREATED, DELIVERED, CANCELLED -> false;
        };

        if (!valid) {
            throw new BusinessException(
                    String.format("Transition invalide : %s → %s", current, next));
        }
    }

    // -------------------------------------------------------------------------
    // Record interne pour les résultats des appels MS2
    // -------------------------------------------------------------------------

    private record VerifiedItem(String productId,
                                String sellerId,
                                Integer quantity,
                                BigDecimal unitPrice) {}
}
