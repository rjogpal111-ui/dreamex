package com.rajpolymath.dreamex.social;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FollowRepository extends JpaRepository<Follow, Follow.Key> {

    boolean existsByFollowerIdAndFolloweeId(Long followerId, Long followeeId);

    /** How many people follow this user. */
    long countByFolloweeId(Long followeeId);

    /** How many people this user follows. */
    long countByFollowerId(Long followerId);

    @Modifying
    @Query("delete from Follow f where f.followerId = :followerId and f.followeeId = :followeeId")
    int deleteFollow(@Param("followerId") Long followerId, @Param("followeeId") Long followeeId);
}
