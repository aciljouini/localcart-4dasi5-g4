package tn.esprit.reviewservice.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.reviewservice.exception.ServiceUnavailableException;

/**
 * Appelé par le circuit breaker quand MS3 est en panne, trop lent ou que le circuit est ouvert.
 * On REFUSE l'avis (503) : accepter un avis non vérifié violerait la règle métier.
 */
@Component
public class OrderClientFallbackFactory implements FallbackFactory<OrderClient> {

    private static final Logger log = LoggerFactory.getLogger(OrderClientFallbackFactory.class);

    @Override
    public OrderClient create(Throwable cause) {
        return (customerId, productId) -> {
            log.warn("MS3 (order-service) indisponible : {}", cause.toString());
            throw new ServiceUnavailableException(
                    "Order service unavailable: purchase cannot be verified, please try again later");
        };
    }
}
