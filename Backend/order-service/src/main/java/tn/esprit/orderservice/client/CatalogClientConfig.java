package tn.esprit.orderservice.client;

import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.orderservice.exception.CatalogServiceException;

/**
 * Configuration Feign pour CatalogClient.
 * Transforme les codes HTTP MS2 en exceptions métier
 * pour que Resilience4j puisse les distinguer.
 *
 * Règle :
 *  - 404 → CatalogProductNotFoundException  (pas une panne : ne déclenche pas le circuit breaker)
 *  - 409 → CatalogStockException            (pas une panne : ne déclenche pas le circuit breaker)
 *  - 5xx / timeout → exception standard     (panne : déclenche le circuit breaker)
 */
@Configuration
public class CatalogClientConfig {

    @Bean
    public ErrorDecoder catalogErrorDecoder() {
        return (methodKey, response) -> {
            if (response.status() == 404) {
                return new CatalogServiceException.ProductNotFoundException(
                        "Produit introuvable ou désactivé dans le catalogue (status 404)");
            }
            if (response.status() == 409) {
                return new CatalogServiceException.InsufficientStockException(
                        "Stock insuffisant pour ce produit (status 409)");
            }
            // 5xx et autres → panne réelle traitée par le circuit breaker
            return new CatalogServiceException.CatalogUnavailableException(
                    "Catalogue indisponible (status " + response.status() + ")");
        };
    }
}
