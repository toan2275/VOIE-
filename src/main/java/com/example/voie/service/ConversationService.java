package com.example.voie.service;

import com.example.voie.entity.dto.request.AppendConversationMessageRequest;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.ConversationStatus;
import org.springframework.data.domain.Pageable;

public interface ConversationService {
    PageResponse<ConversationSessionResponse> getConversations(ConversationStatus status, Pageable pageable);
    ConversationSessionResponse getConversationById(String id);
    ConversationMessageResponse appendMessage(String conversationId, AppendConversationMessageRequest request);
}
