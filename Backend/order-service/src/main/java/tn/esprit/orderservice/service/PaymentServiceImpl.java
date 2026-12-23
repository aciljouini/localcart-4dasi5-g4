package tn.esprit.orderservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderservice.dto.request.PaymentRequest;
import tn.esprit.orderservice.dto.response.PaymentResponse;
import tn.esprit.orderservice.entity.*;
import tn.esprit.orderservice.exception.BusinessException;
import tn.esprit.orderservice.exception.ResourceNotFoundException;
import tn.esprit.orderservice.mapper.PaymentMapper;
import tn.esprit.orderservice.repository.OrderRepository;
import tn.esprit.orderservice.repository.PaymentRepository;
import tn.esprit.orderservice.service.payment.PaymentGateway;
import tn.esprit.orderservice.service.payment.PaymentResult;

import java.time.LocalDateTime;
import java.util.UUID;

import tn.esprit.orderservice.event.OrderEventPublisher;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository   orderRepository;
    private final PaymentGateway    paymentGateway;
    private final PaymentMapper     paymentMapper;
    private final OrderEventPublisher eventPublisher;

    @Override
    public PaymentResponse processPayment(Long orderId, PaymentRequest request, String userId) {
        log.info("Processing payment for order {}", orderId);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));
        OrderAccess.checkCustomer(order, userId);

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException(
                    "La commande doit être en PENDING_PAYMENT pour être payée (statut actuel : "
                    + order.getStatus() + ")");
        }

        // Idempotence
        Payment existing = paymentRepository.findByOrderId(orderId).orElse(null);
        if (existing != null) {
            switch (existing.getStatus()) {
                case COMPLETED -> {
                    log.warn("Payment already COMPLETED for order {}", orderId);
                    return paymentMapper.toResponse(existing);
                }
                case PENDING -> {
                    log.warn("Payment already PENDING for order {}", orderId);
                    return paymentMapper.toResponse(existing);
                }
                case FAILED -> {
                    log.info("Previous payment FAILED for order {}, retrying", orderId);
                    paymentRepository.delete(existing);
                    paymentRepository.flush();
                }
                default -> { /* REFUNDED : ne devrait pas arriver ici */ }
            }
        }

        // Créer le paiement en PENDING
        String transactionRef = "PAY-" + UUID.randomUUID().toString().toUpperCase();
        Payment payment = Payment.builder()
                .order(order)
                .customerId(order.getCustomerId())   // String
                .amount(order.getTotalAmount())
                .method(request.getMethod())
                .status(PaymentStatus.PENDING)
                .transactionRef(transactionRef)
                .build();
        payment = paymentRepository.save(payment);

        // Appel passerelle simulée
        PaymentResult result = paymentGateway.processPayment(
                order.getTotalAmount(), request.getMethod(), request.getCardNumber());

        if (result.isSuccess()) {
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setCompletedAt(LocalDateTime.now());
            // Transition atomique Order → CONFIRMED
            order.setStatus(OrderStatus.CONFIRMED);
            order.setConfirmedAt(LocalDateTime.now());
            orderRepository.save(order);
            // Outbox : PaymentCompleted + OrderConfirmed dans la même transaction
            eventPublisher.publishPaymentCompleted(payment, order);
            log.info("Payment COMPLETED for order {} — txRef={}", orderId, transactionRef);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailedAt(LocalDateTime.now());
            payment.setFailureReason(result.getFailureReason());
            // Outbox : PaymentFailed
            eventPublisher.publishPaymentFailed(payment, order);
            log.warn("Payment FAILED for order {}: {}", orderId, result.getFailureReason());
        }

        return paymentMapper.toResponse(paymentRepository.save(payment));
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByOrderId(Long orderId, String userId, String userRoles) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun paiement pour la commande : " + orderId));
        OrderAccess.checkParticipant(payment.getOrder(), userId, userRoles);
        return paymentMapper.toResponse(payment);
    }

    @Override
    public void refundPayment(Long orderId, String reason, String userId, String userRoles) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));
        OrderAccess.checkSeller(order, userId, userRoles);
        refundPayment(orderId, reason);
    }

    @Override
    public void refundPayment(Long orderId, String reason) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun paiement pour la commande : " + orderId));

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new BusinessException(
                    "Seuls les paiements COMPLETED peuvent être remboursés (statut actuel : "
                    + payment.getStatus() + ")");
        }

        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setRefundedAt(LocalDateTime.now());
        payment.setRefundReason(reason);
        paymentRepository.save(payment);
        log.info("Payment REFUNDED for order {}", orderId);
    }
}
