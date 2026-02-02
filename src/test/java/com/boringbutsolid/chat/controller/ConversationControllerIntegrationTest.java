package com.boringbutsolid.chat.controller;

import com.boringbutsolid.chat.dto.ConversationRequest;
import com.boringbutsolid.chat.entity.Conversation;
import com.boringbutsolid.chat.entity.User;
import com.boringbutsolid.chat.repository.ConversationRepository;
import com.boringbutsolid.chat.repository.UserRepository;
import com.boringbutsolid.chat.security.JwtTokenProvider;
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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ConversationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User userA;
    private User userB;
    private User userC;
    private String tokenA;
    private String tokenB;
    private String tokenC;

    @BeforeEach
    void setUp() {
        conversationRepository.deleteAll();
        userRepository.deleteAll();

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

        userC = userRepository.save(User.builder()
                .username("userC")
                .email("userC@test.com")
                .passwordHash(passwordEncoder.encode("password"))
                .role(User.Role.USER)
                .build());

        tokenA = jwtTokenProvider.generateAccessToken(userA.getId(), userA.getUsername(), userA.getRole().name());
        tokenB = jwtTokenProvider.generateAccessToken(userB.getId(), userB.getUsername(), userB.getRole().name());
        tokenC = jwtTokenProvider.generateAccessToken(userC.getId(), userC.getUsername(), userC.getRole().name());
    }

    @Test
    @DisplayName("Should create new conversation")
    void shouldCreateNewConversation() throws Exception {
        ConversationRequest request = new ConversationRequest(userB.getId());

        mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.otherParticipant.username").value("userB"));
    }

    @Test
    @DisplayName("Should return existing conversation if already exists")
    void shouldReturnExistingConversation() throws Exception {
        // Create initial conversation
        ConversationRequest request = new ConversationRequest(userB.getId());

        String responseJson = mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Try to create again
        String secondResponseJson = mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Should return the same conversation ID
        var firstResponse = objectMapper.readTree(responseJson);
        var secondResponse = objectMapper.readTree(secondResponseJson);
        assert firstResponse.get("id").asText().equals(secondResponse.get("id").asText());
    }

    @Test
    @DisplayName("User A cannot read User B's other conversation")
    void userACannotReadUserBOtherConversation() throws Exception {
        // Create conversation between B and C
        ConversationRequest request = new ConversationRequest(userC.getId());

        String responseJson = mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        UUID conversationId = UUID.fromString(objectMapper.readTree(responseJson).get("id").asText());

        // User A tries to access B-C conversation
        mockMvc.perform(get("/api/conversations/" + conversationId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should close conversation permanently")
    void shouldCloseConversationPermanently() throws Exception {
        // Create conversation
        ConversationRequest request = new ConversationRequest(userB.getId());

        String responseJson = mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        UUID conversationId = UUID.fromString(objectMapper.readTree(responseJson).get("id").asText());

        // Close conversation
        mockMvc.perform(post("/api/conversations/" + conversationId + "/close")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedByUserId").value(userA.getId().toString()));
    }

    @Test
    @DisplayName("Should not allow closing already closed conversation")
    void shouldNotAllowClosingAlreadyClosedConversation() throws Exception {
        // Create and close conversation
        ConversationRequest request = new ConversationRequest(userB.getId());

        String responseJson = mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        UUID conversationId = UUID.fromString(objectMapper.readTree(responseJson).get("id").asText());

        // Close once
        mockMvc.perform(post("/api/conversations/" + conversationId + "/close")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // Try to close again
        mockMvc.perform(post("/api/conversations/" + conversationId + "/close")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Should list only user's own conversations")
    void shouldListOnlyUserOwnConversations() throws Exception {
        // Create A-B conversation
        mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ConversationRequest(userB.getId()))))
                .andExpect(status().isCreated());

        // Create B-C conversation
        mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ConversationRequest(userC.getId()))))
                .andExpect(status().isCreated());

        // User A should only see 1 conversation
        mockMvc.perform(get("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // User B should see 2 conversations
        mockMvc.perform(get("/api/conversations")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // User C should see 1 conversation
        mockMvc.perform(get("/api/conversations")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }
}
