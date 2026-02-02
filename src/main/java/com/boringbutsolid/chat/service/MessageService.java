package com.boringbutsolid.chat.service;

import com.boringbutsolid.chat.dto.MessageDto;
import com.boringbutsolid.chat.dto.SendMessageRequest;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    @Transactional
    public MessageDto sendMessage(UserPrincipal currentUser, SendMessageRequest request) {
        UUID conversationId = request.getConversationId();
        UUID senderId = currentUser.getId();

        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));

        if (!conversation.isParticipant(senderId)) {
            throw new UnauthorizedException("You are not a participant of this conversation");
        }

        if (!conversation.isOpen()) {
            throw new ConversationClosedException();
        }

        // Check for idempotency
        if (request.getClientMessageId() != null) {
            Optional<Message> existingMessage = messageRepository
                    .findByConversationIdAndClientMessageId(conversationId, request.getClientMessageId());
            if (existingMessage.isPresent()) {
                return MessageDto.fromEntity(existingMessage.get());
            }
        }

        User sender = userRepository.findById(senderId)
                .orElseThrow(() -> new ResourceNotFoundException("User", senderId.toString()));

        // Normalize message body
        String normalizedBody = normalizeMessageBody(request.getBody());

        // Get next sequence number
        Long sequence = messageRepository.findMaxSequenceByConversationId(conversationId)
                .map(max -> max + 1)
                .orElse(1L);

        Message message = Message.builder()
                .conversation(conversation)
                .sender(sender)
                .body(normalizedBody)
                .sequence(sequence)
                .clientMessageId(request.getClientMessageId())
                .build();

        message = messageRepository.save(message);

        auditLogService.log(senderId, AuditLog.AuditAction.SEND_MESSAGE,
                "MESSAGE", message.getId(), null);

        return MessageDto.fromEntity(message);
    }

    @Transactional(readOnly = true)
    public Page<MessageDto> getMessages(UserPrincipal currentUser, UUID conversationId,
                                         Long afterSequence, int limit) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));

        if (!conversation.isParticipant(currentUser.getId())) {
            throw new UnauthorizedException("You are not a participant of this conversation");
        }

        Pageable pageable = PageRequest.of(0, Math.min(limit, 100));

        long sequenceFrom = afterSequence != null ? afterSequence : 0L;
        Page<Message> messages = messageRepository
                .findByConversationIdAfterSequence(conversationId, sequenceFrom, pageable);

        return messages.map(MessageDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public Page<MessageDto> getLatestMessages(UserPrincipal currentUser, UUID conversationId, int limit) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));

        if (!conversation.isParticipant(currentUser.getId())) {
            throw new UnauthorizedException("You are not a participant of this conversation");
        }

        Pageable pageable = PageRequest.of(0, Math.min(limit, 100));
        Page<Message> messages = messageRepository.findLatestByConversationId(conversationId, pageable);

        return messages.map(MessageDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public List<MessageDto> getAllMessagesForAdmin(UUID conversationId) {
        List<Message> messages = messageRepository.findAllByConversationId(conversationId);
        return messages.stream().map(MessageDto::fromEntity).toList();
    }

    private String normalizeMessageBody(String body) {
        if (body == null) {
            return "";
        }
        // Normalize whitespace: collapse multiple spaces/newlines, trim
        return body.trim().replaceAll("\\s+", " ");
    }
}
