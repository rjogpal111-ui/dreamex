package com.rajpolymath.dreamex.safety;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BlockRepository extends JpaRepository<Block, Block.Key> {

    boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

    /** True when either person has blocked the other. */
    default boolean eitherBlocked(Long a, Long b) {
        return existsByBlockerIdAndBlockedId(a, b) || existsByBlockerIdAndBlockedId(b, a);
    }

    @Query("select b.blockedId from Block b where b.blockerId = :me")
    List<Long> blockedBy(@Param("me") Long me);

    @Modifying
    @Query("delete from Block b where b.blockerId = :blocker and b.blockedId = :blocked")
    int unblock(@Param("blocker") Long blocker, @Param("blocked") Long blocked);
}
