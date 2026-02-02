package com.boringbutsolid.chat.controller;

import com.boringbutsolid.chat.dto.ConversationDto;
import com.boringbutsolid.chat.dto.ConversationRequest;
import com.boringbutsolid.chat.dto.MessageDto;
import com.boringbutsolid.chat.security.UserPrincipal;
import com.boringbutsolid.chat.service.ConversationService;
import com.boringbutsolid.chat.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/conversations")
@RequiredArgsConstructor
@Tag(name = "Conversations", description = "Conversation management")
@SecurityRequirement(name = "bearerAuth")
public class ConversationController {

    private final ConversationService conversationService;
    private final MessageService messageService;

    @PostMapping
    @Operation(summary = "Create or get existing conversation with another user")
    public ResponseEntity<ConversationDto> createConversation(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ConversationRequest request) {
        ConversationDto conversation = conversationService.createOrGetConversation(currentUser, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(conversation);
    }

    @GetMapping
    @Operation(summary = "List current user's conversations")
    public ResponseEntity<List<ConversationDto>> getConversations(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        List<ConversationDto> conversations = conversationService.getUserConversations(currentUser);
        return ResponseEntity.ok(conversations);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get conversation details")
    public ResponseEntity<ConversationDto> getConversation(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable UUID id) {
        ConversationDto conversation = conversationService.getConversation(currentUser, id);
        return ResponseEntity.ok(conversation);
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Permanently close a conversation")
    public ResponseEntity<ConversationDto> closeConversation(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable UUID id) {
        ConversationDto conversation = conversationService.closeConversation(currentUser, id);
        return ResponseEntity.ok(conversation);
    }

    @GetMapping("/{id}/messages")
    @Operation(summary = "Get messages with pagination")
    public ResponseEntity<Page<MessageDto>> getMessages(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable UUID id,
            @Parameter(description = "Get messages after this sequence number")
            @RequestParam(required = false) Long afterSequence,
            @Parameter(description = "Maximum number of messages to return")
            @RequestParam(defaultValue = "50") int limit) {
        Page<MessageDto> messages = messageService.getMessages(currentUser, id, afterSequence, limit);
        return ResponseEntity.ok(messages);
    }

    @GetMapping("/{id}/messages/latest")
    @Operation(summary = "Get latest messages for initial load")
    public ResponseEntity<Page<MessageDto>> getLatestMessages(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable UUID id,
            @Parameter(description = "Maximum number of messages to return")
            @RequestParam(defaultValue = "50") int limit) {
        Page<MessageDto> messages = messageService.getLatestMessages(currentUser, id, limit);
        return ResponseEntity.ok(messages);
    }
}
