package com.rajpolymath.dreamex.video;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VideoRepository extends JpaRepository<Video, Long> {

    /** Banned people's videos are left out of every list. */
    @EntityGraph(attributePaths = "author")
    List<Video> findByAuthorBannedAtIsNullOrderByCreatedAtDescIdDesc(Pageable pageable);

    @EntityGraph(attributePaths = "author")
    List<Video> findByAuthorUsernameAndAuthorBannedAtIsNullOrderByCreatedAtDescIdDesc(String username,
                                                                                    Pageable pageable);

    @EntityGraph(attributePaths = "author")
    Optional<Video> findWithAuthorById(Long id);

    boolean existsByPublicId(String publicId);

    long countByAuthorId(Long authorId);

    List<Video> findByAuthorId(Long authorId);

    /** Newest videos, leaving out people the viewer has blocked. */
    @Query("select v from Video v join fetch v.author a where a.bannedAt is null and a.id not in "
            + "(select b.blockedId from Block b where b.blockerId = :me) order by v.createdAt desc, v.id desc")
    List<Video> latestFor(@Param("me") Long me, Pageable pageable);

    /** Newest videos from the people this user follows. */
    @Query("select v from Video v join fetch v.author a where a.bannedAt is null and a.id in "
            + "(select f.followeeId from Follow f where f.followerId = :me) order by v.createdAt desc, v.id desc")
    List<Video> followingFeed(@Param("me") Long me, Pageable pageable);
}
