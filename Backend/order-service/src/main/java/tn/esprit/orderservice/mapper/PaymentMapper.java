package tn.esprit.orderservice.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.orderservice.dto.response.PaymentResponse;
import tn.esprit.orderservice.entity.Payment;

/**
 * Mapper pour convertir les entités Payment en DTOs.
 */
@Component
public class PaymentMapper {

    /**
     * Convertit un paiement en réponse DTO.
     */
    public PaymentResponse toResponse(Payment payment) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .orderId(payment.getOrder().getId())
                .customerId(payment.getCustomerId())
                .amount(payment.getAmount())
                .method(payment.getMethod())
                .status(payment.getStatus())
                .transactionRef(payment.getTransactionRef())
                .createdAt(payment.getCreatedAt())
                .completedAt(payment.getCompletedAt())
                .failedAt(payment.getFailedAt())
                .failureReason(payment.getFailureReason())
                .refundedAt(payment.getRefundedAt())
                .refundReason(payment.getRefundReason())
                .build();
    }
}
