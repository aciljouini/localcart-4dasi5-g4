package tn.esprit.orderservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.orderservice.client.dto.ProductDto;
import tn.esprit.orderservice.client.dto.StockCheckRequest;
import tn.esprit.orderservice.client.dto.StockCheckResponse;

/**
 * Client Feign vers MS2 Catalogue (catalog-service).
 * Découverte par Eureka : pas d'URL en dur.
 */
@FeignClient(name = "catalog-service", configuration = CatalogClientConfig.class)
public interface CatalogClient {

    /**
     * Récupère un produit complet (dont sellerId).
     * 404 si produit inconnu ou désactivé.
     */
    @GetMapping("/products/{id}")
    ProductDto getProductById(@PathVariable("id") String productId);

    /**
     * Vérifie le stock et retourne le prix.
     * 200 OK   : {"price": x, "available": true}
     * 404      : produit inconnu ou désactivé
     * 409      : stock insuffisant
     */
    @PostMapping("/products/{id}/stock/check")
    StockCheckResponse checkStock(@PathVariable("id") String productId,
                                  @RequestBody StockCheckRequest request);
}
