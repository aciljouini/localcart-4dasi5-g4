package tn.esprit.reviewservice.dto;

import java.util.Map;

/** Note moyenne d'un produit, nombre d'avis et répartition par étoile (1..5). */
public record RatingSummary(String productId, double average, long count, Map<Integer, Long> distribution) {
}
