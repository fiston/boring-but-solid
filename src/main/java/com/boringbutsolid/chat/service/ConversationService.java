package com.boringbutsolid.chat.service;

import com.boringbutsolid.chat.dto.ConversationDto;
import com.boringbutsolid.chat.dto.ConversationRequest;
import com.boringbutsolid.chat.entity.AuditLog;
import com.boringbutsolid.chat.entity.Conversation;
import com.boringbutsolid.chat.entity.Message;
import com.boringbutsolid.chat.entity.User;
import com.boringbutsolid.chat.exception.ConversationClosedException;
import com.boringbutsolid.chat.exception.ResourceNotFoundException;
import com.boringbutsolid.chat.exception.UnauthorizedException;
import com.boringbutsolid.chat.repository.ConversationRepository;
import com.boringbutsolid.chat.repository.MessageRepository;
import com.boringbutsolid.chat.repository.UserRepository;
import com.boringbutsolid.chat.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    @Transactional
    public ConversationDto createOrGetConversation(UserPrincipal currentUser, ConversationRequest request) {
        UUID currentUserId = currentUser.getId();
        UUID participantId = request.getParticipantId();

        if (currentUserId.equals(participantId)) {
            throw new IllegalArgumentException("Cannot create conversation with yourself");
        }

        User participant = userRepository.findById(participantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", participantId.toString()));

        // Check if conversation already exists
        Optional<Conversation> existingConversation = conversationRepository
                .findByParticipants(currentUserId, participantId);

        if (existingConversation.isPresent()) {
            return buildConversationDto(existingConversation.get(), currentUserId);
        }

        // Create new conversation - ensure participant_a_id < participant_b_id
        User currentUserEntity = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", currentUserId.toString()));

        User participantA;
        User participantB;

        if (currentUserId.compareTo(participantId) < 0) {
            participantA = currentUserEntity;
            participantB = participant;
        } else {
            participantA = participant;
            participantB = currentUserEntity;
        }

        Conversation conversation = Conversation.builder()
                .participantA(participantA)
                .participantB(participantB)
                .status(Conversation.ConversationStatus.OPEN)
                .build();

        conversation = conversationRepository.save(conversation);

        auditLogService.log(currentUserId, AuditLog.AuditAction.CREATE_CONVERSATION,
                "CONVERSATION", conversation.getId(),
                Map.of("participantId", participantId.toString()));

        return buildConversationDto(conversation, currentUserId);
    }

    @Transactional(readOnly = true)
    public List<ConversationDto> getUserConversations(UserPrincipal currentUser) {
        List<Conversation> conversations = conversationRepository.findByParticipantId(currentUser.getId());

        return conversations.stream()
                .map(conv -> buildConversationDto(conv, currentUser.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConversationDto getConversation(UserPrincipal currentUser, UUID conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));

        if (!conversation.isParticipant(currentUser.getId())) {
            throw new UnauthorizedException("You are not a participant of this conversation");
        }

        auditLogService.log(currentUser.getId(), AuditLog.AuditAction.VIEW_CONVERSATION,
                "CONVERSATION", conversationId, null);

        return buildConversationDto(conversation, currentUser.getId());
    }

    @Transactional
    public ConversationDto closeConversation(UserPrincipal currentUser, UUID conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));

        if (!conversation.isParticipant(currentUser.getId())) {
            throw new UnauthorizedException("You are not a participant of this conversation");
        }

        if (!conversation.isOpen()) {
            throw new ConversationClosedException("Conversation is already closed");
        }

        User closingUser = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", currentUser.getId().toString()));

        conversation.setStatus(Conversation.ConversationStatus.CLOSED);
        conversation.setClosedBy(closingUser);
        conversation.setClosedAt(Instant.now());

        conversation = conversationRepository.save(conversation);

        auditLogService.log(currentUser.getId(), AuditLog.AuditAction.CLOSE_CONVERSATION,
                "CONVERSATION", conversationId, null);

        return buildConversationDto(conversation, currentUser.getId());
    }

    @Transactional(readOnly = true)
    public Conversation getConversationEntity(UUID conversationId) {
        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));
    }

    @Transactional(readOnly = true)
    public void validateParticipant(UUID conversationId, UUID userId) {
        Conversation conversation = getConversationEntity(conversationId);
        if (!conversation.isParticipant(userId)) {
            throw new UnauthorizedException("You are not a participant of this conversation");
        }
    }

    @Transactional(readOnly = true)
    public void validateConversationOpen(UUID conversationId) {
        Conversation conversation = getConversationEntity(conversationId);
        if (!conversation.isOpen()) {
            throw new ConversationClosedException();
        }
    }

    private ConversationDto buildConversationDto(Conversation conversation, UUID currentUserId) {
        ConversationDto dto = ConversationDto.fromEntity(conversation, currentUserId);

        // Add last message preview
        messageRepository.findLastByConversationId(conversation.getId())
                .ifPresent(message -> {
                    String preview = message.getBody();
                    if (preview.length() > 100) {
                        preview = preview.substring(0, 100) + "...";
                    }
                    dto.setLastMessage(ConversationDto.MessagePreviewDto.builder()
                            .bodyPreview(preview)
                            .sentAt(message.getSentAt())
                            .senderId(message.getSender().getId())
                            .build());
                });

        return dto;
    }
}
