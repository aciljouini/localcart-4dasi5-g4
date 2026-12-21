package tn.esprit.reviewservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.reviewservice.entity.Review;
import tn.esprit.reviewservice.entity.ReviewStatus;

import java.util.Collection;
import java.util.List;

public interface ReviewRepository extends MongoRepository<Review, String> {

    boolean existsByOrderIdAndProductId(String orderId, String productId);

    List<Review> findByProductIdAndStatusInOrderByCreatedAtDesc(String productId, Collection<ReviewStatus> statuses);

    List<Review> findByStatusOrderByCreatedAtDesc(ReviewStatus status);

    List<Review> findAllByOrderByCreatedAtDesc();
}
