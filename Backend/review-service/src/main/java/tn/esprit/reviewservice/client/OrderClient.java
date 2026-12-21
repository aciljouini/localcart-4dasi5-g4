package tn.esprit.reviewservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Communication SYNCHRONE : MS6 -> MS3 (order-service).
 * MS6 attend la réponse avant de créer l'avis.
 * "order-service" est trouvé par Eureka ; pour tester sans Eureka, renseigner
 * clients.order-service.url dans application.properties.
 */
@FeignClient(name = "order-service",
        url = "${clients.order-service.url:}",
        fallbackFactory = OrderClientFallbackFactory.class)
public interface OrderClient {

    /** true si le client a acheté ce produit. */
    @GetMapping("/orders/verify")
    Boolean verifyPurchase(@RequestParam("customerId") String customerId,
                           @RequestParam("productId") String productId);
}
