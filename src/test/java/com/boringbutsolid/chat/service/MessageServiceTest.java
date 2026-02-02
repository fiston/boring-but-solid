package com.boringbutsolid.chat.service;

import com.boringbutsolid.chat.dto.MessageDto;
import com.boringbutsolid.chat.dto.SendMessageRequest;
import com.boringbutsolid.chat.entity.Conversation;
import com.boringbutsolid.chat.entity.Message;
import com.boringbutsolid.chat.entity.User;
import com.boringbutsolid.chat.exception.ConversationClosedException;
import com.boringbutsolid.chat.exception.UnauthorizedException;
import com.boringbutsolid.chat.repository.ConversationRepository;
import com.boringbutsolid.chat.repository.MessageRepository;
import com.boringbutsolid.chat.repository.UserRepository;
import com.boringbutsolid.chat.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private MessageService messageService;

    private User userA;
    private User userB;
    private User userC;
    private UserPrincipal principalA;
    private Conversation openConversation;
    private Conversation closedConversation;

    @BeforeEach
    void setUp() {
        userA = User.builder()
                .id(UUID.randomUUID())
                .username("userA")
                .email("userA@test.com")
                .role(User.Role.USER)
                .build();

        userB = User.builder()
                .id(UUID.randomUUID())
                .username("userB")
                .email("userB@test.com")
                .role(User.Role.USER)
                .build();

        userC = User.builder()
                .id(UUID.randomUUID())
                .username("userC")
                .email("userC@test.com")
                .role(User.Role.USER)
                .build();

        principalA = UserPrincipal.create(userA);

        UUID smallerId = userA.getId().compareTo(userB.getId()) < 0 ? userA.getId() : userB.getId();
        User participantA = smallerId.equals(userA.getId()) ? userA : userB;
        User participantB = smallerId.equals(userA.getId()) ? userB : userA;

        openConversation = Conversation.builder()
                .id(UUID.randomUUID())
                .participantA(participantA)
                .participantB(participantB)
                .status(Conversation.ConversationStatus.OPEN)
                .createdAt(Instant.now())
                .build();

        closedConversation = Conversation.builder()
                .id(UUID.randomUUID())
                .participantA(participantA)
                .participantB(participantB)
                .status(Conversation.ConversationStatus.CLOSED)
                .closedBy(userB)
                .closedAt(Instant.now())
                .createdAt(Instant.now().minusSeconds(3600))
                .build();
    }

    @Nested
    @DisplayName("Send Message Tests")
    class SendMessageTests {

        @Test
        @DisplayName("Should send message successfully")
        void shouldSendMessageSuccessfully() {
            SendMessageRequest request = SendMessageRequest.builder()
                    .conversationId(openConversation.getId())
                    .body("Hello, World!")
                    .build();

            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));
            when(userRepository.findById(userA.getId()))
                    .thenReturn(Optional.of(userA));
            when(messageRepository.findMaxSequenceByConversationId(openConversation.getId()))
                    .thenReturn(Optional.empty());
            when(messageRepository.save(any(Message.class)))
                    .thenAnswer(invocation -> {
                        Message msg = invocation.getArgument(0);
                        msg.setId(UUID.randomUUID());
                        msg.setSentAt(Instant.now());
                        return msg;
                    });

            MessageDto result = messageService.sendMessage(principalA, request);

            assertThat(result).isNotNull();
            assertThat(result.getBody()).isEqualTo("Hello, World!");
            assertThat(result.getSenderId()).isEqualTo(userA.getId());
            verify(messageRepository).save(any(Message.class));
        }

        @Test
        @DisplayName("Should reject message from non-participant")
        void shouldRejectMessageFromNonParticipant() {
            UserPrincipal principalC = UserPrincipal.create(userC);

            SendMessageRequest request = SendMessageRequest.builder()
                    .conversationId(openConversation.getId())
                    .body("Hello!")
                    .build();

            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));

            assertThatThrownBy(() -> messageService.sendMessage(principalC, request))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("Should reject message to closed conversation")
        void shouldRejectMessageToClosedConversation() {
            SendMessageRequest request = SendMessageRequest.builder()
                    .conversationId(closedConversation.getId())
                    .body("Hello!")
                    .build();

            when(conversationRepository.findById(closedConversation.getId()))
                    .thenReturn(Optional.of(closedConversation));

            assertThatThrownBy(() -> messageService.sendMessage(principalA, request))
                    .isInstanceOf(ConversationClosedException.class);
        }

        @Test
        @DisplayName("Should handle idempotent send with clientMessageId")
        void shouldHandleIdempotentSend() {
            String clientMessageId = "client-123";
            SendMessageRequest request = SendMessageRequest.builder()
                    .conversationId(openConversation.getId())
                    .body("Hello!")
                    .clientMessageId(clientMessageId)
                    .build();

            Message existingMessage = Message.builder()
                    .id(UUID.randomUUID())
                    .conversation(openConversation)
                    .sender(userA)
                    .body("Hello!")
                    .sequence(1L)
                    .clientMessageId(clientMessageId)
                    .sentAt(Instant.now())
                    .build();

            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));
            when(messageRepository.findByConversationIdAndClientMessageId(openConversation.getId(), clientMessageId))
                    .thenReturn(Optional.of(existingMessage));

            MessageDto result = messageService.sendMessage(principalA, request);

            assertThat(result.getClientMessageId()).isEqualTo(clientMessageId);
            verify(messageRepository, never()).save(any(Message.class));
        }

        @Test
        @DisplayName("Should normalize message whitespace")
        void shouldNormalizeMessageWhitespace() {
            SendMessageRequest request = SendMessageRequest.builder()
                    .conversationId(openConversation.getId())
                    .body("  Hello    World  ")
                    .build();

            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));
            when(userRepository.findById(userA.getId()))
                    .thenReturn(Optional.of(userA));
            when(messageRepository.findMaxSequenceByConversationId(openConversation.getId()))
                    .thenReturn(Optional.of(5L));
            when(messageRepository.save(any(Message.class)))
                    .thenAnswer(invocation -> {
                        Message msg = invocation.getArgument(0);
                        assertThat(msg.getBody()).isEqualTo("Hello World");
                        assertThat(msg.getSequence()).isEqualTo(6L);
                        msg.setId(UUID.randomUUID());
                        msg.setSentAt(Instant.now());
                        return msg;
                    });

            messageService.sendMessage(principalA, request);

            verify(messageRepository).save(any(Message.class));
        }
    }
}
