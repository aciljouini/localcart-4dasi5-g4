package tn.esprit.reviewservice.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Déclare la queue "reviewQueue" (comme jobQueue dans l'atelier).
 * MS6 publie dedans, MS2 (catalog-service) l'écoute avec @RabbitListener.
 * Elle est déclarée ici aussi, pour exister même si MS2 n'a pas encore démarré.
 */
@Configuration
public class RabbitMQConfig {

    public static final String REVIEW_QUEUE = "reviewQueue";

    @Bean
    public Queue reviewQueue() {
        return new Queue(REVIEW_QUEUE, true);
    }
}
