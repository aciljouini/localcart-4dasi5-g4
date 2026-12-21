package tn.esprit.userservice.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.userservice.entity.Post;

import java.util.Collection;
import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    /**
     * Feed: viewer's own posts plus posts of followed authors, cursor-paginated.
     * The Pageable supplies LIMIT only; the ordering is explicit below and the
     * offset is always 0 because the cursor carries the position.
     */
    @Query("""
            select p from Post p
            where (p.authorId = :viewer or p.authorId in :followedIds)
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findFeedPage(@Param("viewer") String viewer,
                            @Param("followedIds") Collection<String> followedIds,
                            @Param("cursor") Long cursor,
                            Pageable pageable);

    @Modifying
    @Query("update Post p set p.likesCount = p.likesCount + 1 where p.id = :postId")
    int incrementLikesCount(@Param("postId") Long postId);

    @Modifying
    @Query("update Post p set p.likesCount = case when p.likesCount > 0 then p.likesCount - 1 else 0 end where p.id = :postId")
    int decrementLikesCount(@Param("postId") Long postId);

    @Modifying
    @Query("update Post p set p.sharesCount = p.sharesCount + 1 where p.id = :postId")
    int incrementSharesCount(@Param("postId") Long postId);

    long countByOriginalPostId(Long originalPostId);
}
