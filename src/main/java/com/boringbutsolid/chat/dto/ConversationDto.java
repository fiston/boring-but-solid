package com.boringbutsolid.chat.dto;

import com.boringbutsolid.chat.entity.Conversation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationDto {

    private UUID id;
    private ParticipantDto otherParticipant;
    private String status;
    private Instant closedAt;
    private UUID closedByUserId;
    private Instant createdAt;
    private MessagePreviewDto lastMessage;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ParticipantDto {
        private UUID id;
        private String username;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MessagePreviewDto {
        private String bodyPreview;
        private Instant sentAt;
        private UUID senderId;
    }

    public static ConversationDto fromEntity(Conversation conversation, UUID currentUserId) {
        var otherParticipant = conversation.getOtherParticipant(currentUserId);
        return ConversationDto.builder()
                .id(conversation.getId())
                .otherParticipant(ParticipantDto.builder()
                        .id(otherParticipant.getId())
                        .username(otherParticipant.getUsername())
                        .build())
                .status(conversation.getStatus().name())
                .closedAt(conversation.getClosedAt())
                .closedByUserId(conversation.getClosedBy() != null ? conversation.getClosedBy().getId() : null)
                .createdAt(conversation.getCreatedAt())
                .build();
    }

    public static ConversationDto fromEntityForAdmin(Conversation conversation) {
        return ConversationDto.builder()
                .id(conversation.getId())
                .otherParticipant(ParticipantDto.builder()
                        .id(conversation.getParticipantB().getId())
                        .username(conversation.getParticipantB().getUsername())
                        .build())
                .status(conversation.getStatus().name())
                .closedAt(conversation.getClosedAt())
                .closedByUserId(conversation.getClosedBy() != null ? conversation.getClosedBy().getId() : null)
                .createdAt(conversation.getCreatedAt())
                .build();
    }
}
