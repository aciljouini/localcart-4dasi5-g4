package tn.esprit.userservice.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Table(name = "likes",
       uniqueConstraints = @UniqueConstraint(name = "uk_likes_post_user", columnNames = {"postId", "userId"}),
       indexes = @Index(name = "idx_likes_post", columnList = "postId"))
public class Like {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "postId", nullable = false)
    private Long postId;                            // plain value; no FK cascade (deletion is service-driven)

    @Column(name = "userId", nullable = false)
    private String userId;

    @Column(name = "createdAt", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
