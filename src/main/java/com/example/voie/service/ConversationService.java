package com.example.voie.service;

import com.example.voie.entity.dto.request.AppendConversationMessageRequest;
import com.example.voie.entity.dto.request.CreateConversationRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.UpdateConversationStatusRequest;
import com.example.voie.entity.dto.response.ConversationAiWorkspaceResponse;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.ConversationStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ConversationService {

    default PageResponse<ConversationSessionResponse> getConversations(ConversationStatus status, Pageable pageable) {
        return getConversations(status, null, pageable);
    }

    PageResponse<ConversationSessionResponse> getConversations(ConversationStatus status, String keyword, Pageable pageable);

    ConversationSessionResponse createConversation(CreateConversationRequest request);

    ConversationSessionResponse getConversationById(String id);

    ConversationSessionResponse markAsRead(String id);

    ConversationSessionResponse updateStatus(String id, UpdateConversationStatusRequest request);

    ConversationMessageResponse appendMessage(String conversationId, AppendConversationMessageRequest request);

    ConversationAiWorkspaceResponse runAiAssist(
            String conversationId,
            List<String> selectedMessageIds,
            boolean useLlm,
            LlmOptionsRequest llmOptions
    );
}
