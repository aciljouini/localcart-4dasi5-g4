package tn.esprit.reviewservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReportRequest(
        @NotBlank String reporterId,
        @NotBlank @Size(max = 500) String reason) {
}
