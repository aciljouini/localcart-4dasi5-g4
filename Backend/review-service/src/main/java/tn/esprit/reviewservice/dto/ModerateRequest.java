package tn.esprit.reviewservice.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.reviewservice.entity.ReviewStatus;

/** Décision du modérateur : PUBLISHED (garder) ou HIDDEN (masquer). */
public record ModerateRequest(@NotNull ReviewStatus status) {
}
