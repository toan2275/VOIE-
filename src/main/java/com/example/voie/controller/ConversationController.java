package com.example.voie.controller;

import com.example.voie.entity.dto.request.AppendConversationMessageRequest;
import com.example.voie.entity.dto.request.ConversationAiAssistRequest;
import com.example.voie.entity.dto.request.CreateConversationRequest;
import com.example.voie.entity.dto.request.UpdateConversationStatusRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.ConversationAiWorkspaceResponse;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.ConversationService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/conversations-inbox")
@RequiredArgsConstructor
@Tag(name = "Pancake AI Workspace", description = "Unified Pancake conversations, LLM assistant, and M3 hybrid extraction")
@RateLimit(key = "conversations-inbox", limit = 120, duration = 60, type = RateLimitType.USER)
public class ConversationController {

    private final ConversationService conversationService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "List persisted Pancake conversation threads with optional active queue, status & keyword filter")
    public BaseResponse<PageResponse<ConversationSessionResponse>> getConversations(
            @RequestParam(required = false) ConversationStatus status,
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        boolean effectiveActiveOnly = Boolean.TRUE.equals(activeOnly);
        return BaseResponse.success(
                conversationService.getConversations(status, effectiveActiveOnly, keyword, PageRequest.of(page, size)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Create a new persisted Pancake conversation session")
    public BaseResponse<ConversationSessionResponse> createConversation(
            @Valid @RequestBody CreateConversationRequest request) {
        return BaseResponse.success(
                conversationService.createConversation(request),
                "Tạo phiên hội thoại Pancake AI thành công");
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "Get conversation thread detail with ordered messages and AI workspace snapshots")
    public BaseResponse<ConversationSessionResponse> getConversationById(@PathVariable String id) {
        return BaseResponse.success(conversationService.getConversationById(id));
    }

    @PatchMapping("/{id}/read")
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "Reset unread counter when an operator opens the conversation")
    public BaseResponse<ConversationSessionResponse> markAsRead(@PathVariable String id) {
        return BaseResponse.success(conversationService.markAsRead(id));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Update conversation workflow status or assigned operator")
    public BaseResponse<ConversationSessionResponse> updateStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateConversationStatusRequest request) {
        return BaseResponse.success(conversationService.updateStatus(id, request));
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Append a customer or staff message to the conversation thread")
    public BaseResponse<ConversationMessageResponse> appendMessage(
            @PathVariable String id,
            @Valid @RequestBody AppendConversationMessageRequest request) {
        return BaseResponse.success(conversationService.appendMessage(id, request));
    }

    @PostMapping("/{id}/ai-assist")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Run M3 extraction + LLM CSKH assist across selected or all turns of the conversation")
    public BaseResponse<ConversationAiWorkspaceResponse> runAiAssist(
            @PathVariable String id,
            @Valid @RequestBody(required = false) ConversationAiAssistRequest request) {
        boolean useLlm = request != null && Boolean.TRUE.equals(request.getUseLlm());
        return BaseResponse.success(conversationService.runAiAssist(
                id,
                request != null ? request.getSelectedMessageIds() : null,
                useLlm,
                request != null ? request.getLlm() : null));
    }
}
