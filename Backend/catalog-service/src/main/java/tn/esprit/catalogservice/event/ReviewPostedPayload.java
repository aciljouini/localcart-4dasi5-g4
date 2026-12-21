package tn.esprit.catalogservice.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReviewPostedPayload(
        String reviewId,
        String productId,
        String customerId,
        String sellerId,
        int rating,
        String createdAt
) {}