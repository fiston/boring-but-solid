package com.boringbutsolid.chat.websocket;

import com.boringbutsolid.chat.dto.MessageDto;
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
public class ChatEvent {

    private EventType type;
    private UUID conversationId;
    private MessageDto message;
    private UUID closedByUserId;
    private Instant timestamp;

    public enum EventType {
        MESSAGE,
        CONVERSATION_CLOSED,
        ERROR
    }

    public static ChatEvent messageEvent(MessageDto message) {
        return ChatEvent.builder()
                .type(EventType.MESSAGE)
                .conversationId(message.getConversationId())
                .message(message)
                .timestamp(Instant.now())
                .build();
    }

    public static ChatEvent conversationClosedEvent(UUID conversationId, UUID closedByUserId) {
        return ChatEvent.builder()
                .type(EventType.CONVERSATION_CLOSED)
                .conversationId(conversationId)
                .closedByUserId(closedByUserId)
                .timestamp(Instant.now())
                .build();
    }

    public static ChatEvent errorEvent(UUID conversationId, String errorMessage) {
        MessageDto errorDto = MessageDto.builder()
                .body(errorMessage)
                .build();

        return ChatEvent.builder()
                .type(EventType.ERROR)
                .conversationId(conversationId)
                .message(errorDto)
                .timestamp(Instant.now())
                .build();
    }
}
