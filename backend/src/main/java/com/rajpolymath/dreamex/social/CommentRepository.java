package com.rajpolymath.dreamex.social;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @EntityGraph(attributePaths = "author")
    List<Comment> findByVideoIdOrderByCreatedAtDescIdDesc(Long videoId, Pageable pageable);

    long countByVideoId(Long videoId);

    @Query("select c.videoId, count(c) from Comment c where c.videoId in :ids group by c.videoId")
    List<Object[]> countByVideoIds(@Param("ids") Collection<Long> ids);
}
