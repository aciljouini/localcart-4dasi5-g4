package tn.esprit.reviewservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReplyRequest(
        String sellerId, // ignoré : voir header X-User-Id
        @NotBlank @Size(max = 2000) String text) {
}
