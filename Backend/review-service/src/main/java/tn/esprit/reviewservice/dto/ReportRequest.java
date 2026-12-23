package tn.esprit.reviewservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReportRequest(
        String reporterId, // ignoré : voir header X-User-Id
        @NotBlank @Size(max = 500) String reason) {
}
