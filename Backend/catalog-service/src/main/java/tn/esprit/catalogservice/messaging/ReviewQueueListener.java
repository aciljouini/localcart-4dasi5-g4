package tn.esprit.catalogservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.catalogservice.event.ReviewPostedPayload;
import tn.esprit.catalogservice.service.RatingService;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * CONSOMMATEUR de MS6 Avis, file "reviewQueue".
 * MS6 envoie un simple texte : ReviewPosted;reviewId=...;productId=...;rating=5
 * On le découpe, puis RatingService met à jour la note moyenne.
 */
@Component
public class ReviewQueueListener {

    private static final Logger log = LoggerFactory.getLogger(ReviewQueueListener.class);

    private final RatingService ratingService;

    public ReviewQueueListener(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    /**
     * queuesToDeclare crée la file si MS6 n'a pas encore démarré.
     * SimpleMessageConverter : ici on reçoit du texte, pas du JSON.
     */
    @RabbitListener(
            queuesToDeclare = @Queue("reviewQueue"),
            messageConverter = "#{new org.springframework.amqp.support.converter.SimpleMessageConverter()}")
    public void onReviewPosted(Message message) {
        String texte = new String(message.getBody(), StandardCharsets.UTF_8).trim();
        log.info("Avis reçu de MS6 : {}", texte);

        Map<String, String> champs = new HashMap<>();
        for (String partie : texte.split(";")) {
            String[] cleValeur = partie.split("=", 2);
            if (cleValeur.length == 2) {
                champs.put(cleValeur[0].trim(), cleValeur[1].trim());
            }
        }

        String reviewId = champs.get("reviewId");
        String productId = champs.get("productId");
        String rating = champs.get("rating");
        if (reviewId == null || productId == null || rating == null) {
            log.warn("Message ignoré, il manque reviewId, productId ou rating : {}", texte);
            return;
        }

        ratingService.onReviewPosted(new ReviewPostedPayload(
                reviewId, productId, null, null, Integer.parseInt(rating), null));
        log.info("Avis {} traité pour le produit {}", reviewId, productId);
    }
}