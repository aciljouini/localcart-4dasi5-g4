package tn.esprit.userservice.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.userservice.entity.Follow;

import java.util.Collection;
import java.util.List;

public interface FollowRepository extends JpaRepository<Follow, Long> {

    boolean existsByFollowerIdAndFollowedId(String followerId, String followedId);

    @Modifying
    long deleteByFollowerIdAndFollowedId(String followerId, String followedId);

    Page<Follow> findByFollowedId(String followedId, Pageable pageable);

    @Query("select f.followedId from Follow f where f.followerId = :followerId")
    List<String> findFollowedIds(@Param("followerId") String followerId);

    /** Users without any follower are absent from the result. */
    @Query("select f.followedId as userId, count(f) as followers from Follow f where f.followedId in :userIds group by f.followedId")
    List<FollowerCount> countFollowers(@Param("userIds") Collection<String> userIds);

    interface FollowerCount {
        String getUserId();

        long getFollowers();
    }
}
