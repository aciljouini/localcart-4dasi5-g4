package tn.esprit.catalogservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;
import java.util.Map;

public record ProductRequest(
        @NotBlank String sellerId,
        @NotBlank String name,
        String description,
        @Positive double price,
        @NotBlank String categoryId,
        Map<String, Object> attributes,
        List<String> imageUrls,
        @PositiveOrZero int stock
) {}