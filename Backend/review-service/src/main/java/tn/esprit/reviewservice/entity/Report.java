package tn.esprit.reviewservice.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Signalement d'un avis : 0..* par avis, un seul par (avis, signaleur). */
@Document(collection = "reports")
@CompoundIndex(name = "uniq_review_reporter", def = "{'reviewId': 1, 'reporterId': 1}", unique = true)
public class Report {

    @Id
    private String id;
    private String reviewId;
    private String reporterId;
    private String reason;
    private Instant createdAt;

    public Report() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReviewId() { return reviewId; }
    public void setReviewId(String reviewId) { this.reviewId = reviewId; }
    public String getReporterId() { return reporterId; }
    public void setReporterId(String reporterId) { this.reporterId = reporterId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
