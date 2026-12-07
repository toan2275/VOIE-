package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.AppendConversationMessageRequest;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.repository.ConversationMessageRepository;
import com.example.voie.repository.ConversationSessionRepository;
import com.example.voie.service.ConversationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {

    private final ConversationSessionRepository conversationRepository;
    private final ConversationMessageRepository messageRepository;

    @Override
    public PageResponse<ConversationSessionResponse> getConversations(ConversationStatus status, Pageable pageable) {
        // TODO: Triển khai lấy danh sách phiên hội thoại từ DB
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public ConversationSessionResponse getConversationById(String id) {
        // TODO: Triển khai lấy chi tiết hội thoại kèm danh sách tin nhắn
        return ConversationSessionResponse.builder()
                .id(id)
                .channel("PANCAKE")
                .customerName("Khách mẫu (Skeleton)")
                .status(ConversationStatus.OPEN)
                .messages(List.of())
                .build();
    }

    @Override
    public ConversationMessageResponse appendMessage(String conversationId, AppendConversationMessageRequest request) {
        // TODO: Lưu tin nhắn mới vào DB và kích hoạt trích xuất tự động nếu là CUSTOMER
        return ConversationMessageResponse.builder()
                .senderType(request.getSenderType())
                .senderName(request.getSenderName())
                .messageText(request.getMessageText())
                .intent(request.getIntent())
                .sentAt(LocalDateTime.now())
                .build();
    }
}
