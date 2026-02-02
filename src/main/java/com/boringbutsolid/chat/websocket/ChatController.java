package com.boringbutsolid.chat.websocket;

import com.boringbutsolid.chat.dto.MessageDto;
import com.boringbutsolid.chat.dto.SendMessageRequest;
import com.boringbutsolid.chat.exception.ConversationClosedException;
import com.boringbutsolid.chat.exception.RateLimitExceededException;
import com.boringbutsolid.chat.exception.UnauthorizedException;
import com.boringbutsolid.chat.security.UserPrincipal;
import com.boringbutsolid.chat.service.ConversationService;
import com.boringbutsolid.chat.service.MessageService;
import com.boringbutsolid.chat.service.RateLimitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ChatController {

    private final MessageService messageService;
    private final ConversationService conversationService;
    private final SimpMessagingTemplate messagingTemplate;
    private final RateLimitService rateLimitService;

    @MessageMapping("/chat.send")
    public void sendMessage(@Payload ChatMessage chatMessage, Principal principal) {
        UserPrincipal userPrincipal = extractUserPrincipal(principal);
        UUID userId = userPrincipal.getId();
        UUID conversationId = chatMessage.getConversationId();

        // Rate limiting
        if (!rateLimitService.tryConsume(userId)) {
            sendErrorToUser(principal, conversationId, "Rate limit exceeded. Please slow down.");
            return;
        }

        try {
            // Validate participant and conversation status
            conversationService.validateParticipant(conversationId, userId);
            conversationService.validateConversationOpen(conversationId);

            SendMessageRequest request = SendMessageRequest.builder()
                    .conversationId(conversationId)
                    .body(chatMessage.getBody())
                    .clientMessageId(chatMessage.getClientMessageId())
                    .build();

            MessageDto messageDto = messageService.sendMessage(userPrincipal, request);

            // Broadcast to conversation topic
            ChatEvent event = ChatEvent.messageEvent(messageDto);
            messagingTemplate.convertAndSend("/topic/conversation." + conversationId, event);

            log.debug("Message sent to conversation {}", conversationId);

        } catch (UnauthorizedException e) {
            log.warn("Unauthorized send attempt by user {} to conversation {}", userId, conversationId);
            sendErrorToUser(principal, conversationId, "You are not a participant of this conversation");
        } catch (ConversationClosedException e) {
            log.debug("Attempt to send message to closed conversation {}", conversationId);
            sendErrorToUser(principal, conversationId, "Conversation is closed");
        } catch (Exception e) {
            log.error("Error sending message", e);
            sendErrorToUser(principal, conversationId, "Failed to send message");
        }
    }

    @MessageMapping("/chat.close")
    public void closeConversation(@Payload CloseConversationMessage message, Principal principal) {
        UserPrincipal userPrincipal = extractUserPrincipal(principal);
        UUID conversationId = message.getConversationId();

        try {
            conversationService.closeConversation(userPrincipal, conversationId);

            // Broadcast conversation closed event
            ChatEvent event = ChatEvent.conversationClosedEvent(conversationId, userPrincipal.getId());
            messagingTemplate.convertAndSend("/topic/conversation." + conversationId, event);

            log.info("Conversation {} closed by user {}", conversationId, userPrincipal.getId());

        } catch (Exception e) {
            log.error("Error closing conversation", e);
            sendErrorToUser(principal, conversationId, "Failed to close conversation");
        }
    }

    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public ChatEvent handleException(Exception exception) {
        log.error("WebSocket error", exception);
        return ChatEvent.errorEvent(null, exception.getMessage());
    }

    private UserPrincipal extractUserPrincipal(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth) {
            return (UserPrincipal) auth.getPrincipal();
        }
        throw new IllegalStateException("Invalid principal type");
    }

    private void sendErrorToUser(Principal principal, UUID conversationId, String message) {
        ChatEvent errorEvent = ChatEvent.errorEvent(conversationId, message);
        messagingTemplate.convertAndSendToUser(principal.getName(), "/queue/errors", errorEvent);
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CloseConversationMessage {
        private UUID conversationId;
    }
}
