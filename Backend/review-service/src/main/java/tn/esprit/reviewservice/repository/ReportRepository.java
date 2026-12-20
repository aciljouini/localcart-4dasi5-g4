package tn.esprit.reviewservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.reviewservice.entity.Report;

import java.util.List;

public interface ReportRepository extends MongoRepository<Report, String> {

    List<Report> findByReviewIdOrderByCreatedAtDesc(String reviewId);

    boolean existsByReviewIdAndReporterId(String reviewId, String reporterId);

    long countByReviewId(String reviewId);

    void deleteByReviewId(String reviewId);
}
