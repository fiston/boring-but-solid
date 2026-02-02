package com.boringbutsolid.chat.controller;

import com.boringbutsolid.chat.dto.ConversationDto;
import com.boringbutsolid.chat.dto.MessageDto;
import com.boringbutsolid.chat.security.UserPrincipal;
import com.boringbutsolid.chat.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Admin operations - requires ROLE_ADMIN")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/conversations")
    @Operation(summary = "Search conversations with filters")
    public ResponseEntity<Page<ConversationDto>> searchConversations(
            @AuthenticationPrincipal UserPrincipal admin,
            @Parameter(description = "Filter by user ID")
            @RequestParam(required = false) UUID userId,
            @Parameter(description = "Filter by status (OPEN or CLOSED)")
            @RequestParam(required = false) String status,
            @Parameter(description = "Filter from date (ISO format)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateFrom,
            @Parameter(description = "Filter to date (ISO format)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        Page<ConversationDto> conversations = adminService.searchConversations(
                admin, userId, status, dateFrom, dateTo, pageable);

        return ResponseEntity.ok(conversations);
    }

    @GetMapping("/conversations/{id}/messages")
    @Operation(summary = "Get all messages in a conversation")
    public ResponseEntity<List<MessageDto>> getConversationMessages(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable UUID id) {

        List<MessageDto> messages = adminService.getConversationMessages(admin, id);
        return ResponseEntity.ok(messages);
    }

    @GetMapping("/conversations/{id}/export")
    @Operation(summary = "Export full conversation transcript")
    public ResponseEntity<AdminService.TranscriptExport> exportTranscript(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable UUID id,
            @Parameter(description = "Export format: json or text")
            @RequestParam(defaultValue = "json") String format) {

        if ("text".equalsIgnoreCase(format)) {
            String textTranscript = adminService.exportTranscriptAsText(admin, id);
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(AdminService.TranscriptExport.builder()
                            .conversationId(id)
                            .build());
        }

        AdminService.TranscriptExport export = adminService.exportTranscript(admin, id, format);
        return ResponseEntity.ok(export);
    }

    @GetMapping("/conversations/{id}/export/text")
    @Operation(summary = "Export conversation as plain text")
    public ResponseEntity<String> exportTranscriptAsText(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable UUID id) {

        String textTranscript = adminService.exportTranscriptAsText(admin, id);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .body(textTranscript);
    }
}
