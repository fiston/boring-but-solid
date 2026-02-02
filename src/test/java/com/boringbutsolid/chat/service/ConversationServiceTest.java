package com.boringbutsolid.chat.service;

import com.boringbutsolid.chat.dto.ConversationDto;
import com.boringbutsolid.chat.dto.ConversationRequest;
import com.boringbutsolid.chat.entity.Conversation;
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
class ConversationServiceTest {

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private ConversationService conversationService;

    private User userA;
    private User userB;
    private User userC;
    private UserPrincipal principalA;
    private Conversation openConversation;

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

        // Ensure proper ordering for conversation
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
    }

    @Nested
    @DisplayName("Authorization Tests")
    class AuthorizationTests {

        @Test
        @DisplayName("Should allow participant to view conversation")
        void participantCanViewConversation() {
            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));

            ConversationDto result = conversationService.getConversation(principalA, openConversation.getId());

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(openConversation.getId());
        }

        @Test
        @DisplayName("Should deny non-participant access to conversation")
        void nonParticipantCannotViewConversation() {
            UserPrincipal principalC = UserPrincipal.create(userC);

            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));

            assertThatThrownBy(() -> conversationService.getConversation(principalC, openConversation.getId()))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("not a participant");
        }

        @Test
        @DisplayName("Should allow participant to close conversation")
        void participantCanCloseConversation() {
            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));
            when(userRepository.findById(userA.getId()))
                    .thenReturn(Optional.of(userA));
            when(conversationRepository.save(any(Conversation.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            ConversationDto result = conversationService.closeConversation(principalA, openConversation.getId());

            assertThat(result.getStatus()).isEqualTo("CLOSED");
            verify(conversationRepository).save(any(Conversation.class));
        }

        @Test
        @DisplayName("Should deny non-participant from closing conversation")
        void nonParticipantCannotCloseConversation() {
            UserPrincipal principalC = UserPrincipal.create(userC);

            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));

            assertThatThrownBy(() -> conversationService.closeConversation(principalC, openConversation.getId()))
                    .isInstanceOf(UnauthorizedException.class);
        }
    }

    @Nested
    @DisplayName("Closing Logic Tests")
    class ClosingLogicTests {

        @Test
        @DisplayName("Should not allow reopening closed conversation")
        void cannotReopenClosedConversation() {
            openConversation.setStatus(Conversation.ConversationStatus.CLOSED);
            openConversation.setClosedBy(userB);
            openConversation.setClosedAt(Instant.now());

            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));

            assertThatThrownBy(() -> conversationService.closeConversation(principalA, openConversation.getId()))
                    .isInstanceOf(ConversationClosedException.class)
                    .hasMessageContaining("already closed");
        }

        @Test
        @DisplayName("Should set closed metadata when closing")
        void shouldSetClosedMetadata() {
            when(conversationRepository.findById(openConversation.getId()))
                    .thenReturn(Optional.of(openConversation));
            when(userRepository.findById(userA.getId()))
                    .thenReturn(Optional.of(userA));
            when(conversationRepository.save(any(Conversation.class)))
                    .thenAnswer(invocation -> {
                        Conversation saved = invocation.getArgument(0);
                        assertThat(saved.getStatus()).isEqualTo(Conversation.ConversationStatus.CLOSED);
                        assertThat(saved.getClosedBy()).isEqualTo(userA);
                        assertThat(saved.getClosedAt()).isNotNull();
                        return saved;
                    });

            conversationService.closeConversation(principalA, openConversation.getId());

            verify(conversationRepository).save(any(Conversation.class));
        }
    }

    @Nested
    @DisplayName("Create Conversation Tests")
    class CreateConversationTests {

        @Test
        @DisplayName("Should create new conversation if not exists")
        void shouldCreateNewConversation() {
            ConversationRequest request = new ConversationRequest(userB.getId());

            when(userRepository.findById(userB.getId())).thenReturn(Optional.of(userB));
            when(conversationRepository.findByParticipants(userA.getId(), userB.getId()))
                    .thenReturn(Optional.empty());
            when(userRepository.findById(userA.getId())).thenReturn(Optional.of(userA));
            when(conversationRepository.save(any(Conversation.class)))
                    .thenAnswer(invocation -> {
                        Conversation conv = invocation.getArgument(0);
                        conv.setId(UUID.randomUUID());
                        conv.setCreatedAt(Instant.now());
                        return conv;
                    });

            ConversationDto result = conversationService.createOrGetConversation(principalA, request);

            assertThat(result).isNotNull();
            verify(conversationRepository).save(any(Conversation.class));
        }

        @Test
        @DisplayName("Should return existing conversation if exists")
        void shouldReturnExistingConversation() {
            ConversationRequest request = new ConversationRequest(userB.getId());

            when(userRepository.findById(userB.getId())).thenReturn(Optional.of(userB));
            when(conversationRepository.findByParticipants(userA.getId(), userB.getId()))
                    .thenReturn(Optional.of(openConversation));

            ConversationDto result = conversationService.createOrGetConversation(principalA, request);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(openConversation.getId());
            verify(conversationRepository, never()).save(any(Conversation.class));
        }

        @Test
        @DisplayName("Should not allow creating conversation with self")
        void shouldNotAllowConversationWithSelf() {
            ConversationRequest request = new ConversationRequest(userA.getId());

            assertThatThrownBy(() -> conversationService.createOrGetConversation(principalA, request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("yourself");
        }
    }
}
