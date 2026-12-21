package tn.esprit.catalogservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.catalogservice.config.RabbitMQConfig;
import tn.esprit.catalogservice.event.EventEnvelope;
import tn.esprit.catalogservice.event.ReviewPostedPayload;
import tn.esprit.catalogservice.service.RatingService;

@Component
public class ReviewEventsListener {

    private static final Logger log = LoggerFactory.getLogger(ReviewEventsListener.class);
    private final RatingService ratingService;

    public ReviewEventsListener(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    @RabbitListener(queues = RabbitMQConfig.RATING_QUEUE)
    public void onReviewPosted(EventEnvelope<ReviewPostedPayload> event) {
        log.info("Événement reçu : ReviewPosted ({})", event.eventId());
        ratingService.onReviewPosted(event.payload());
    }
}