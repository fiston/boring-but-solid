package com.boringbutsolid.chat.service;

import com.boringbutsolid.chat.dto.ConversationDto;
import com.boringbutsolid.chat.dto.MessageDto;
import com.boringbutsolid.chat.entity.AuditLog;
import com.boringbutsolid.chat.entity.Conversation;
import com.boringbutsolid.chat.exception.ResourceNotFoundException;
import com.boringbutsolid.chat.repository.ConversationRepository;
import com.boringbutsolid.chat.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final ConversationRepository conversationRepository;
    private final MessageService messageService;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public Page<ConversationDto> searchConversations(
            UserPrincipal admin,
            UUID userId,
            String status,
            Instant dateFrom,
            Instant dateTo,
            Pageable pageable) {

        Conversation.ConversationStatus statusEnum = null;
        if (status != null && !status.isEmpty()) {
            statusEnum = Conversation.ConversationStatus.valueOf(status.toUpperCase());
        }

        Page<Conversation> conversations = conversationRepository.findByFilters(
                userId, statusEnum, dateFrom, dateTo, pageable);

        auditLogService.log(admin.getId(), AuditLog.AuditAction.ADMIN_LIST_CONVERSATIONS,
                "CONVERSATION", null,
                Map.of(
                        "userId", userId != null ? userId.toString() : "null",
                        "status", status != null ? status : "null",
                        "resultCount", conversations.getTotalElements()
                ));

        return conversations.map(ConversationDto::fromEntityForAdmin);
    }

    @Transactional(readOnly = true)
    public List<MessageDto> getConversationMessages(UserPrincipal admin, UUID conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));

        auditLogService.log(admin.getId(), AuditLog.AuditAction.ADMIN_VIEW_CONVERSATION,
                "CONVERSATION", conversationId, null);

        return messageService.getAllMessagesForAdmin(conversationId);
    }

    @Transactional(readOnly = true)
    public TranscriptExport exportTranscript(UserPrincipal admin, UUID conversationId, String format) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId.toString()));

        List<MessageDto> messages = messageService.getAllMessagesForAdmin(conversationId);

        auditLogService.log(admin.getId(), AuditLog.AuditAction.ADMIN_EXPORT_TRANSCRIPT,
                "CONVERSATION", conversationId,
                Map.of("format", format, "messageCount", messages.size()));

        return TranscriptExport.builder()
                .conversationId(conversationId)
                .participantA(ConversationDto.ParticipantDto.builder()
                        .id(conversation.getParticipantA().getId())
                        .username(conversation.getParticipantA().getUsername())
                        .build())
                .participantB(ConversationDto.ParticipantDto.builder()
                        .id(conversation.getParticipantB().getId())
                        .username(conversation.getParticipantB().getUsername())
                        .build())
                .status(conversation.getStatus().name())
                .createdAt(conversation.getCreatedAt())
                .closedAt(conversation.getClosedAt())
                .closedByUserId(conversation.getClosedBy() != null ? conversation.getClosedBy().getId() : null)
                .messages(messages)
                .exportedAt(Instant.now())
                .exportedBy(admin.getId())
                .build();
    }

    public String exportTranscriptAsText(UserPrincipal admin, UUID conversationId) {
        TranscriptExport export = exportTranscript(admin, conversationId, "text");

        StringBuilder sb = new StringBuilder();
        sb.append("=== CONVERSATION TRANSCRIPT ===\n");
        sb.append("Conversation ID: ").append(export.getConversationId()).append("\n");
        sb.append("Participants: ").append(export.getParticipantA().getUsername())
                .append(" <-> ").append(export.getParticipantB().getUsername()).append("\n");
        sb.append("Status: ").append(export.getStatus()).append("\n");
        sb.append("Created: ").append(export.getCreatedAt()).append("\n");
        if (export.getClosedAt() != null) {
            sb.append("Closed: ").append(export.getClosedAt()).append("\n");
        }
        sb.append("================================\n\n");

        for (MessageDto message : export.getMessages()) {
            sb.append("[").append(message.getSentAt()).append("] ");
            sb.append(message.getSenderUsername()).append(": ");
            sb.append(message.getBody()).append("\n");
        }

        sb.append("\n=== END OF TRANSCRIPT ===\n");
        sb.append("Exported by admin: ").append(admin.getUsername()).append("\n");
        sb.append("Exported at: ").append(export.getExportedAt()).append("\n");

        return sb.toString();
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    public static class TranscriptExport {
        private UUID conversationId;
        private ConversationDto.ParticipantDto participantA;
        private ConversationDto.ParticipantDto participantB;
        private String status;
        private Instant createdAt;
        private Instant closedAt;
        private UUID closedByUserId;
        private List<MessageDto> messages;
        private Instant exportedAt;
        private UUID exportedBy;
    }
}
