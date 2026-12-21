package tn.esprit.reviewservice.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Réponse du vendeur : 0..1 par avis (index unique sur reviewId). */
@Document(collection = "seller_replies")
public class SellerReply {

    @Id
    private String id;
    @Indexed(unique = true)
    private String reviewId;
    private String sellerId;
    private String text;
    private Instant createdAt;

    public SellerReply() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReviewId() { return reviewId; }
    public void setReviewId(String reviewId) { this.reviewId = reviewId; }
    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
