package tn.esprit.reviewservice.dto;

import tn.esprit.reviewservice.entity.Review;
import tn.esprit.reviewservice.entity.ReviewStatus;
import tn.esprit.reviewservice.entity.SellerReply;

import java.time.Instant;

/** Un avis avec la réponse du vendeur (null s'il n'a pas répondu). */
public record ReviewResponse(
        String id,
        String productId,
        String customerId,
        String sellerId,
        String orderId,
        Integer rating,
        String comment,
        ReviewStatus status,
        Instant createdAt,
        long reportCount,
        SellerReply reply) {

    public static ReviewResponse of(Review r, SellerReply reply, long reportCount) {
        return new ReviewResponse(r.getId(), r.getProductId(), r.getCustomerId(), r.getSellerId(),
                r.getOrderId(), r.getRating(), r.getComment(), r.getStatus(), r.getCreatedAt(),
                reportCount, reply);
    }
}
