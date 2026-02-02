package com.boringbutsolid.chat.repository;

import com.boringbutsolid.chat.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MessageRepository extends JpaRepository<Message, UUID> {

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :conversationId AND m.sequence > :afterSequence ORDER BY m.sequence ASC")
    Page<Message> findByConversationIdAfterSequence(
            @Param("conversationId") UUID conversationId,
            @Param("afterSequence") Long afterSequence,
            Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :conversationId ORDER BY m.sequence DESC")
    Page<Message> findLatestByConversationId(@Param("conversationId") UUID conversationId, Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :conversationId ORDER BY m.sequence ASC")
    List<Message> findAllByConversationId(@Param("conversationId") UUID conversationId);

    @Query("SELECT MAX(m.sequence) FROM Message m WHERE m.conversation.id = :conversationId")
    Optional<Long> findMaxSequenceByConversationId(@Param("conversationId") UUID conversationId);

    Optional<Message> findByConversationIdAndClientMessageId(UUID conversationId, String clientMessageId);

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :conversationId ORDER BY m.sequence DESC LIMIT 1")
    Optional<Message> findLastByConversationId(@Param("conversationId") UUID conversationId);
}
