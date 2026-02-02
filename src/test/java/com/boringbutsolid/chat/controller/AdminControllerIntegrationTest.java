package com.boringbutsolid.chat.controller;

import com.boringbutsolid.chat.dto.ConversationRequest;
import com.boringbutsolid.chat.dto.SendMessageRequest;
import com.boringbutsolid.chat.entity.User;
import com.boringbutsolid.chat.repository.ConversationRepository;
import com.boringbutsolid.chat.repository.MessageRepository;
import com.boringbutsolid.chat.repository.UserRepository;
import com.boringbutsolid.chat.security.JwtTokenProvider;
import com.boringbutsolid.chat.security.UserPrincipal;
import com.boringbutsolid.chat.service.ConversationService;
import com.boringbutsolid.chat.service.MessageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User adminUser;
    private User regularUser;
    private User userA;
    private User userB;
    private String adminToken;
    private String userToken;
    private UUID conversationId;

    @BeforeEach
    void setUp() {
        messageRepository.deleteAll();
        conversationRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = userRepository.save(User.builder()
                .username("admin")
                .email("admin@test.com")
                .passwordHash(passwordEncoder.encode("password"))
                .role(User.Role.ADMIN)
                .build());

        regularUser = userRepository.save(User.builder()
                .username("regularUser")
                .email("regular@test.com")
                .passwordHash(passwordEncoder.encode("password"))
                .role(User.Role.USER)
                .build());

        userA = userRepository.save(User.builder()
                .username("userA")
                .email("userA@test.com")
                .passwordHash(passwordEncoder.encode("password"))
                .role(User.Role.USER)
                .build());

        userB = userRepository.save(User.builder()
                .username("userB")
                .email("userB@test.com")
                .passwordHash(passwordEncoder.encode("password"))
                .role(User.Role.USER)
                .build());

        adminToken = jwtTokenProvider.generateAccessToken(
                adminUser.getId(), adminUser.getUsername(), adminUser.getRole().name());
        userToken = jwtTokenProvider.generateAccessToken(
                regularUser.getId(), regularUser.getUsername(), regularUser.getRole().name());

        // Create a conversation with messages for testing
        UserPrincipal principalA = UserPrincipal.create(userA);
        var conversationDto = conversationService.createOrGetConversation(
                principalA, new ConversationRequest(userB.getId()));
        conversationId = conversationDto.getId();

        // Add some messages
        messageService.sendMessage(principalA, SendMessageRequest.builder()
                .conversationId(conversationId)
                .body("Hello from A")
                .build());

        UserPrincipal principalB = UserPrincipal.create(userB);
        messageService.sendMessage(principalB, SendMessageRequest.builder()
                .conversationId(conversationId)
                .body("Hello from B")
                .build());
    }

    @Test
    @DisplayName("Admin can list all conversations")
    void adminCanListAllConversations() throws Exception {
        mockMvc.perform(get("/api/admin/conversations")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThan(0))));
    }

    @Test
    @DisplayName("Admin can view conversation messages")
    void adminCanViewConversationMessages() throws Exception {
        mockMvc.perform(get("/api/admin/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].body").value("Hello from A"))
                .andExpect(jsonPath("$[1].body").value("Hello from B"));
    }

    @Test
    @DisplayName("Admin can export transcript as JSON")
    void adminCanExportTranscriptAsJson() throws Exception {
        mockMvc.perform(get("/api/admin/conversations/" + conversationId + "/export")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("format", "json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value(conversationId.toString()))
                .andExpect(jsonPath("$.messages", hasSize(2)))
                .andExpect(jsonPath("$.exportedBy").value(adminUser.getId().toString()));
    }

    @Test
    @DisplayName("Admin can export transcript as text")
    void adminCanExportTranscriptAsText() throws Exception {
        mockMvc.perform(get("/api/admin/conversations/" + conversationId + "/export/text")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.TEXT_PLAIN))
                .andExpect(content().string(containsString("CONVERSATION TRANSCRIPT")))
                .andExpect(content().string(containsString("Hello from A")))
                .andExpect(content().string(containsString("Hello from B")));
    }

    @Test
    @DisplayName("Regular user cannot access admin endpoints")
    void regularUserCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/conversations")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/conversations/" + conversationId + "/export")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin can filter conversations by user")
    void adminCanFilterConversationsByUser() throws Exception {
        mockMvc.perform(get("/api/admin/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("userId", userA.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    @DisplayName("Admin can filter conversations by status")
    void adminCanFilterConversationsByStatus() throws Exception {
        mockMvc.perform(get("/api/admin/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("status", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("OPEN"));
    }
}
