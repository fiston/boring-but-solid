package com.boringbutsolid.chat.repository;

import com.boringbutsolid.chat.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    @Query("SELECT c FROM Conversation c WHERE " +
           "(c.participantA.id = :userA AND c.participantB.id = :userB) OR " +
           "(c.participantA.id = :userB AND c.participantB.id = :userA)")
    Optional<Conversation> findByParticipants(@Param("userA") UUID userA, @Param("userB") UUID userB);

    @Query("SELECT c FROM Conversation c WHERE c.participantA.id = :userId OR c.participantB.id = :userId ORDER BY c.createdAt DESC")
    List<Conversation> findByParticipantId(@Param("userId") UUID userId);

    @Query("SELECT c FROM Conversation c WHERE c.participantA.id = :userId OR c.participantB.id = :userId ORDER BY c.createdAt DESC")
    Page<Conversation> findByParticipantId(@Param("userId") UUID userId, Pageable pageable);

    // Admin queries
    @Query("SELECT c FROM Conversation c WHERE " +
           "(:userId IS NULL OR c.participantA.id = :userId OR c.participantB.id = :userId) AND " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:dateFrom IS NULL OR c.createdAt >= :dateFrom) AND " +
           "(:dateTo IS NULL OR c.createdAt <= :dateTo) " +
           "ORDER BY c.createdAt DESC")
    Page<Conversation> findByFilters(
            @Param("userId") UUID userId,
            @Param("status") Conversation.ConversationStatus status,
            @Param("dateFrom") Instant dateFrom,
            @Param("dateTo") Instant dateTo,
            Pageable pageable);
}
