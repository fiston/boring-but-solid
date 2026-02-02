package com.boringbutsolid.chat.dto;

import com.boringbutsolid.chat.entity.Message;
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
public class MessageDto {

    private UUID messageId;
    private UUID conversationId;
    private UUID senderId;
    private String senderUsername;
    private String body;
    private Long sequence;
    private String clientMessageId;
    private Instant sentAt;

    public static MessageDto fromEntity(Message message) {
        return MessageDto.builder()
                .messageId(message.getId())
                .conversationId(message.getConversation().getId())
                .senderId(message.getSender().getId())
                .senderUsername(message.getSender().getUsername())
                .body(message.getBody())
                .sequence(message.getSequence())
                .clientMessageId(message.getClientMessageId())
                .sentAt(message.getSentAt())
                .build();
    }
}
