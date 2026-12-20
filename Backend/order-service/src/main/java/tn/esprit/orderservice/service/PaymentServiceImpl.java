package tn.esprit.orderservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderservice.dto.request.PaymentRequest;
import tn.esprit.orderservice.dto.response.PaymentResponse;
import tn.esprit.orderservice.entity.Order;
import tn.esprit.orderservice.entity.OrderStatus;
import tn.esprit.orderservice.entity.Payment;
import tn.esprit.orderservice.entity.PaymentStatus;
import tn.esprit.orderservice.exception.BusinessException;
import tn.esprit.orderservice.exception.ResourceNotFoundException;
import tn.esprit.orderservice.mapper.PaymentMapper;
import tn.esprit.orderservice.repository.OrderRepository;
import tn.esprit.orderservice.repository.PaymentRepository;
import tn.esprit.orderservice.service.payment.PaymentGateway;
import tn.esprit.orderservice.service.payment.PaymentResult;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Implémentation du service de gestion des paiements.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final PaymentGateway paymentGateway;
    private final PaymentMapper paymentMapper;

    @Override
    public PaymentResponse processPayment(Long orderId, PaymentRequest request) {
        log.info("Processing payment for order {}", orderId);

        // 1. Récupérer la commande
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderId));

        // 2. Vérifier que la commande est en PENDING_PAYMENT
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException(
                    "La commande doit être en statut PENDING_PAYMENT pour être payée (statut actuel : " + order.getStatus() + ")");
        }

        // 3. Vérifier idempotence : si un paiement existe déjà
        Payment existingPayment = paymentRepository.findByOrderId(orderId).orElse(null);

        if (existingPayment != null) {
            if (existingPayment.getStatus() == PaymentStatus.COMPLETED) {
                log.warn("Payment already completed for order {}, returning existing payment", orderId);
                return paymentMapper.toResponse(existingPayment);
            }

            if (existingPayment.getStatus() == PaymentStatus.PENDING) {
                log.warn("Payment already pending for order {}, returning existing payment", orderId);
                return paymentMapper.toResponse(existingPayment);
            }

            // Si FAILED, on autorise un retry en supprimant l'ancien
            if (existingPayment.getStatus() == PaymentStatus.FAILED) {
                log.info("Previous payment failed for order {}, retrying payment", orderId);
                paymentRepository.delete(existingPayment);
            }
        }

        // 4. Générer référence de transaction unique
        String transactionRef = "PAY-" + UUID.randomUUID().toString().toUpperCase();

        // 5. Créer l'entité Payment en statut PENDING
        Payment payment = Payment.builder()
                .order(order)
                .customerId(order.getCustomerId())
                .amount(order.getTotalAmount())
                .method(request.getMethod())
                .status(PaymentStatus.PENDING)
                .transactionRef(transactionRef)
                .build();

        payment = paymentRepository.save(payment);

        // 6. Appeler la passerelle de paiement
        PaymentResult result = paymentGateway.processPayment(
                order.getTotalAmount(),
                request.getMethod(),
                request.getCardNumber()
        );

        // 7. Mettre à jour le paiement selon le résultat
        if (result.isSuccess()) {
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setCompletedAt(LocalDateTime.now());

            // 8. Transaction atomique : Order.status = CONFIRMED + confirmedAt
            order.setStatus(OrderStatus.CONFIRMED);
            order.setConfirmedAt(LocalDateTime.now());
            orderRepository.save(order);

            log.info("Payment completed successfully for order {}, transactionRef={}", orderId, transactionRef);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailedAt(LocalDateTime.now());
            payment.setFailureReason(result.getFailureReason());

            // Order reste en PENDING_PAYMENT pour permettre retry
            log.warn("Payment failed for order {}: {}", orderId, result.getFailureReason());
        }

        payment = paymentRepository.save(payment);
        return paymentMapper.toResponse(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByOrderId(Long orderId) {
        log.debug("Fetching payment for order {}", orderId);

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun paiement trouvé pour la commande : " + orderId));

        return paymentMapper.toResponse(payment);
    }

    @Override
    public void refundPayment(Long orderId, String reason) {
        log.info("Refunding payment for order {}: {}", orderId, reason);

        // 1. Récupérer le paiement
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun paiement trouvé pour la commande : " + orderId));

        // 2. Vérifier que le paiement est COMPLETED
        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new BusinessException(
                    "Seuls les paiements avec statut COMPLETED peuvent être remboursés (statut actuel : " + payment.getStatus() + ")");
        }

        // 3. Mettre à jour le paiement
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setRefundedAt(LocalDateTime.now());
        payment.setRefundReason(reason);

        paymentRepository.save(payment);
        log.info("Payment refunded successfully for order {}", orderId);
    }
}
