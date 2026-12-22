package tn.esprit.reviewservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.reviewservice.dto.PurchaseVerificationResponse;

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

    /** MS3 répond {"hasPurchased": true/false, "orderId": ..., "sellerId": ...}. */
    @GetMapping("/orders/verify")
    PurchaseVerificationResponse verifyPurchase(@RequestParam("customerId") String customerId,
                           @RequestParam("productId") String productId);
}
