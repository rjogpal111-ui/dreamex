package com.rajpolymath.dreamex.video;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VideoRepository extends JpaRepository<Video, Long> {

    @EntityGraph(attributePaths = "author")
    List<Video> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    @EntityGraph(attributePaths = "author")
    List<Video> findByAuthorUsernameOrderByCreatedAtDescIdDesc(String username, Pageable pageable);

    @EntityGraph(attributePaths = "author")
    Optional<Video> findWithAuthorById(Long id);

    boolean existsByPublicId(String publicId);
}
