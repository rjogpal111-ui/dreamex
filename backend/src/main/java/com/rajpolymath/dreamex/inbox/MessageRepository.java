package com.rajpolymath.dreamex.inbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** Messages between two people, newest first, older than beforeId. */
    @Query("select m from Message m where m.id < :beforeId and ((m.senderId = :a and m.recipientId = :b) "
            + "or (m.senderId = :b and m.recipientId = :a)) order by m.id desc")
    List<Message> thread(@Param("a") Long a, @Param("b") Long b, @Param("beforeId") Long beforeId,
                         Pageable pageable);

    /** Newest messages sent or received by this user, used to build the conversation list. */
    @Query("select m from Message m where m.senderId = :me or m.recipientId = :me order by m.id desc")
    List<Message> recentInvolving(@Param("me") Long me, Pageable pageable);

    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    @Query("select m.senderId, count(m) from Message m where m.recipientId = :me and m.readAt is null "
            + "group by m.senderId")
    List<Object[]> unreadBySender(@Param("me") Long me);

    @Modifying
    @Query("update Message m set m.readAt = :now where m.recipientId = :me and m.senderId = :other "
            + "and m.readAt is null")
    int markRead(@Param("me") Long me, @Param("other") Long other, @Param("now") LocalDateTime now);
}
