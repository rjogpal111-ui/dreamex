package com.rajpolymath.dreamex.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    Optional<EmailVerification> findFirstByUserIdOrderByIdDesc(Long userId);

    @Modifying
    @Query("delete from EmailVerification r where r.userId = :userId")
    int deleteAllForUser(@Param("userId") Long userId);
}
