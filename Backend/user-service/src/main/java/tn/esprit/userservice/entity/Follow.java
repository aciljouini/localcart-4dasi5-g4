package tn.esprit.userservice.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "follows",
        uniqueConstraints = @UniqueConstraint(name = "uk_follows_follower_followed", columnNames = {"followerId", "followedId"}),
        indexes = {
                @Index(name = "idx_follows_follower", columnList = "followerId"),
                @Index(name = "idx_follows_followed", columnList = "followedId")
        })
public class Follow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "followerId", nullable = false)
    private String followerId;

    @Column(name = "followedId", nullable = false)
    private String followedId;

    @Column(name = "createdAt", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
