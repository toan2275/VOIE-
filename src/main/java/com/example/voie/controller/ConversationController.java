package com.example.voie.controller;

import com.example.voie.entity.dto.request.AppendConversationMessageRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.service.ConversationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/conversations-inbox")
@RequiredArgsConstructor
@Tag(name = "Conversations Inbox (Skeleton)", description = "Persistent omnichannel chat sessions & assignments")
public class ConversationController {

    private final ConversationService conversationService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "[Skeleton] List persistent omnichannel conversation threads")
    public BaseResponse<PageResponse<ConversationSessionResponse>> getConversations(
            @RequestParam(required = false) ConversationStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return BaseResponse.success(conversationService.getConversations(status, PageRequest.of(page, size)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "[Skeleton] Get conversation thread detail with persisted messages")
    public BaseResponse<ConversationSessionResponse> getConversationById(@PathVariable String id) {
        return BaseResponse.success(conversationService.getConversationById(id));
    }

    @PostMapping("/{id}/messages")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "[Skeleton] Append a chat turn message to a persisted conversation")
    public BaseResponse<ConversationMessageResponse> appendMessage(
            @PathVariable String id,
            @Valid @RequestBody AppendConversationMessageRequest request) {
        return BaseResponse.success(conversationService.appendMessage(id, request));
    }
}
