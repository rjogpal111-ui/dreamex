package com.rajpolymath.dreamex.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    @Query("select new com.rajpolymath.dreamex.user.AccountState(u.bannedAt, u.emailVerified) "
            + "from User u where u.id = :id")
    Optional<AccountState> findAccountState(@Param("id") Long id);

    Optional<User> findByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    List<User> findTop20ByUsernameStartingWithIgnoreCaseOrDisplayNameStartingWithIgnoreCaseOrderByUsernameAsc(
            String username, String displayName);
}
