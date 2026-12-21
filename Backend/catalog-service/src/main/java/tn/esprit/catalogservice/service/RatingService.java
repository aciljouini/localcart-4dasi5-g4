package tn.esprit.catalogservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.catalogservice.event.EventTypes;
import tn.esprit.catalogservice.event.ReviewPostedPayload;
import tn.esprit.catalogservice.model.ProcessedEvent;
import tn.esprit.catalogservice.model.Product;
import tn.esprit.catalogservice.repository.ProcessedEventRepository;
import tn.esprit.catalogservice.repository.ProductRepository;

import java.util.List;

@Service
public class RatingService {

    private static final Logger log = LoggerFactory.getLogger(RatingService.class);

    private final ProductRepository productRepository;
    private final ProcessedEventRepository processedEvents;

    public RatingService(ProductRepository productRepository, ProcessedEventRepository processedEvents) {
        this.productRepository = productRepository;
        this.processedEvents = processedEvents;
    }

    /** ReviewPosted (MS6) : met à jour la note moyenne */
    public void onReviewPosted(ReviewPostedPayload review) {
        String key = EventTypes.REVIEW_POSTED + ":" + review.reviewId();
        if (processedEvents.existsById(key)) {
            log.info("ReviewPosted {} déjà traité, ignoré", review.reviewId());
            return;
        }
        if (review.rating() < 1 || review.rating() > 5) {
            throw new IllegalArgumentException("Note invalide : " + review.rating());
        }
        Product p = productRepository.findById(review.productId()).orElse(null);
        if (p == null) {
            log.warn("ReviewPosted pour un produit inconnu : {}", review.productId());
        } else {
            int newCount = p.getRatingCount() + 1;
            double newAverage = (p.getAverageRating() * p.getRatingCount() + review.rating()) / newCount;
            p.setRatingCount(newCount);
            p.setAverageRating(Math.round(newAverage * 100.0) / 100.0);
            productRepository.save(p);
        }
        processedEvents.save(new ProcessedEvent(key, EventTypes.REVIEW_POSTED, List.of()));
    }
}