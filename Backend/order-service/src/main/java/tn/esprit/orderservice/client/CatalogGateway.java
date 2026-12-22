package tn.esprit.orderservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.orderservice.client.dto.ProductDto;
import tn.esprit.orderservice.client.dto.StockCheckRequest;
import tn.esprit.orderservice.client.dto.StockCheckResponse;
import tn.esprit.orderservice.exception.CatalogServiceException;

import java.math.BigDecimal;

/**
 * Passerelle vers MS2 Catalogue.
 *
 * Séparée de OrderServiceImpl pour que @CircuitBreaker soit sur un bean Spring distinct :
 * l'appel passe par le proxy AOP et le circuit breaker s'active correctement.
 *
 * Règles du fallback :
 *  - ProductNotFoundException (404) et InsufficientStockException (409) sont relancées telles quelles
 *    → elles ne comptent PAS comme panne dans le circuit breaker (configuré dans application.properties)
 *  - Toute autre erreur (connexion refusée, timeout, circuit ouvert) → CatalogUnavailableException (503)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CatalogGateway {

    private final CatalogClient catalogClient;

    /**
     * Appelle MS2 pour un article : récupère sellerId puis vérifie le stock et le prix.
     * La méthode est publique pour que le proxy AOP intercepte l'appel.
     */
    @CircuitBreaker(name = "catalogService", fallbackMethod = "catalogFallback")
    public VerifiedItem verifyItem(String productId, int quantity) {
        // a. Récupérer sellerId depuis MS2 (stock/check ne le retourne pas)
        ProductDto product = catalogClient.getProductById(productId);
        String sellerId = product.getSellerId();

        // b. Vérifier stock et récupérer le prix officiel
        StockCheckResponse stockCheck = catalogClient.checkStock(
                productId,
                new StockCheckRequest(quantity)
        );

        log.info("MS2 OK — product={}, price={}, sellerId={}",
                productId, stockCheck.getPrice(), sellerId);

        return new VerifiedItem(productId, sellerId, quantity, stockCheck.getPrice());
    }

    /**
     * Fallback activé par Resilience4j quand :
     *  - le circuit est OPEN
     *  - une CatalogUnavailableException ou feign.RetryableException est levée
     *
     * Les exceptions métier (404, 409) traversent directement sans passer ici
     * car elles sont dans ignoreExceptions dans application.properties.
     */
    @SuppressWarnings("unused")
    public VerifiedItem catalogFallback(String productId, int quantity, Throwable t) {
        // Laisser passer 404 et 409 telles quelles (ne devraient pas arriver ici
        // grâce à ignoreExceptions, mais double sécurité)
        if (t instanceof CatalogServiceException.ProductNotFoundException re) throw re;
        if (t instanceof CatalogServiceException.InsufficientStockException re) throw re;

        log.error("Catalog unavailable for product={}: {}", productId, t.getMessage());
        throw new CatalogServiceException.CatalogUnavailableException(
                "Le service catalogue est indisponible. Veuillez réessayer plus tard.");
    }

    /**
     * DTO interne représentant un article validé par MS2.
     */
    public record VerifiedItem(
            String productId,
            String sellerId,
            Integer quantity,
            BigDecimal unitPrice
    ) {}
}
