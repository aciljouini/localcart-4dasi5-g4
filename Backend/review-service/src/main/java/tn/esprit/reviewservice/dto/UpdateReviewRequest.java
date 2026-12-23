package tn.esprit.reviewservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Le client auteur modifie sa note et/ou son commentaire. */
public record UpdateReviewRequest(
        String customerId, // ignoré : voir header X-User-Id
        @NotNull @Min(1) @Max(5) Integer rating,
        @Size(max = 2000) String comment) {
}
