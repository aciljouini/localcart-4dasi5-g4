package tn.esprit.reviewservice.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Avis d'un acheteur vérifié. Un seul avis par achat :
 * l'index unique (orderId, productId) l'impose aussi côté MongoDB.
 */
@Document(collection = "reviews")
@CompoundIndex(name = "uniq_order_product", def = "{'orderId': 1, 'productId': 1}", unique = true)
public class Review {

    @Id
    private String id;
    @Indexed
    private String productId;
    private String customerId;
    private String sellerId;
    private String orderId;
    private Integer rating;          // 1..5
    private String comment;
    private ReviewStatus status;
    private Instant createdAt;

    public Review() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public ReviewStatus getStatus() { return status; }
    public void setStatus(ReviewStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
