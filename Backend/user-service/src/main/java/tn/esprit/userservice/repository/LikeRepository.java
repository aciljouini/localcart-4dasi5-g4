package tn.esprit.userservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import tn.esprit.userservice.entity.Like;

public interface LikeRepository extends JpaRepository<Like, Long> {

    boolean existsByPostIdAndUserId(Long postId, String userId);

    boolean existsByPostId(Long postId);

    @Modifying
    long deleteByPostIdAndUserId(Long postId, String userId);

    @Modifying
    long deleteByPostId(Long postId);

    long countByPostId(Long postId);
}
