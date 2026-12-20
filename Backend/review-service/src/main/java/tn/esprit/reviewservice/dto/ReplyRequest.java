package tn.esprit.reviewservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReplyRequest(
        @NotBlank String sellerId,
        @NotBlank @Size(max = 2000) String text) {
}
