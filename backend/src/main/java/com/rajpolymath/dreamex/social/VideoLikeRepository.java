package com.rajpolymath.dreamex.social;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface VideoLikeRepository extends JpaRepository<VideoLike, VideoLike.Key> {

    boolean existsByUserIdAndVideoId(Long userId, Long videoId);

    long countByVideoId(Long videoId);

    @Query("select l.videoId, count(l) from VideoLike l where l.videoId in :ids group by l.videoId")
    List<Object[]> countByVideoIds(@Param("ids") Collection<Long> ids);

    @Query("select l.videoId from VideoLike l where l.userId = :userId and l.videoId in :ids")
    List<Long> likedAmong(@Param("userId") Long userId, @Param("ids") Collection<Long> ids);

    @Modifying
    @Query("delete from VideoLike l where l.userId = :userId and l.videoId = :videoId")
    int deleteLike(@Param("userId") Long userId, @Param("videoId") Long videoId);
}
