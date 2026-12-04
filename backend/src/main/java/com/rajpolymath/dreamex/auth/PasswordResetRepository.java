package com.rajpolymath.dreamex.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, Long> {

    Optional<PasswordReset> findFirstByUserIdOrderByIdDesc(Long userId);

    @Modifying
    @Query("delete from PasswordReset r where r.userId = :userId")
    int deleteAllForUser(@Param("userId") Long userId);
}
