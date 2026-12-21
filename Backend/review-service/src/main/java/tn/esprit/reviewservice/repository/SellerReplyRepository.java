package tn.esprit.reviewservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.reviewservice.entity.SellerReply;

import java.util.Optional;

public interface SellerReplyRepository extends MongoRepository<SellerReply, String> {

    Optional<SellerReply> findByReviewId(String reviewId);

    boolean existsByReviewId(String reviewId);

    void deleteByReviewId(String reviewId);
}
