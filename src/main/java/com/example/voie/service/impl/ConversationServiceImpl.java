package com.example.voie.service.impl;

import com.example.voie.entity.ConversationMessage;
import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.Customer;
import com.example.voie.entity.dto.request.AppendConversationMessageRequest;
import com.example.voie.entity.dto.request.AssistConversationRequest;
import com.example.voie.entity.dto.request.CreateConversationRequest;
import com.example.voie.entity.dto.request.ExtractTurnsRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.TurnInputRequest;
import com.example.voie.entity.dto.request.UpdateConversationStatusRequest;
import com.example.voie.entity.dto.response.ConversationAiAssistResponse;
import com.example.voie.entity.dto.response.ConversationAiWorkspaceResponse;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.ExtractionMethod;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.entity.enums.MessageSenderType;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.repository.ConversationMessageRepository;
import com.example.voie.repository.ConversationSessionRepository;
import com.example.voie.repository.CustomerRepository;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.ConversationService;
import com.example.voie.service.ExtractionService;
import com.example.voie.service.LlmAssistantService;
import com.example.voie.utils.TextUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {

    private static final Pattern PHONE_SNIPPET_PATTERN = Pattern.compile("(?:\\+?84|0)[0-9.\\-\\s]{7,14}");

    private final ConversationSessionRepository conversationRepository;
    private final ConversationMessageRepository messageRepository;
    private final CustomerRepository customerRepository;
    private final ExtractionService extractionService;
    private final LlmAssistantService llmAssistantService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ConversationSessionResponse> getConversations(
            ConversationStatus status,
            String keyword,
            Pageable pageable) {
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<ConversationSession> page = conversationRepository.searchConversations(status, normalizedKeyword, pageable);
        List<ConversationSessionResponse> content = page.getContent().stream()
                .map(session -> toSessionResponse(session, null))
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional
    public ConversationSessionResponse createConversation(CreateConversationRequest request) {
        LocalDateTime now = LocalDateTime.now();
        String customerName = request.getCustomerName().trim();
        String channel = request.getChannel() != null && !request.getChannel().isBlank()
                ? request.getChannel().trim().toUpperCase(Locale.ROOT)
                : "PANCAKE";
        String assignedTo = request.getAssignedTo() != null && !request.getAssignedTo().isBlank()
                ? request.getAssignedTo().trim()
                : SecurityUtils.getCurrentUsername();

        ConversationSession session = ConversationSession.builder()
                .channel(channel)
                .externalThreadId("PCK-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT))
                .customerName(customerName)
                .status(ConversationStatus.OPEN)
                .assignedTo(assignedTo)
                .unreadCount(0)
                .lastMessageAt(now)
                .build();

        session = conversationRepository.save(session);

        if (request.getInitialMessage() != null && !request.getInitialMessage().isBlank()) {
            String text = request.getInitialMessage().trim();
            ConversationMessage firstMessage = ConversationMessage.builder()
                    .conversation(session)
                    .senderType(MessageSenderType.CUSTOMER)
                    .senderName(customerName)
                    .messageText(text)
                    .isAiSuggested(false)
                    .sentAt(now)
                    .build();
            messageRepository.save(firstMessage);

            session.setUnreadCount(1);
            session.setLastMessagePreview(truncate(text, 240));
            tryAttachCustomerByText(session, text);
            session = conversationRepository.save(session);
        }

        List<ConversationMessageResponse> messages = messageRepository
                .findByConversation_IdOrderBySentAtAsc(session.getId())
                .stream()
                .map(this::toMessageResponse)
                .toList();
        return toSessionResponse(session, messages);
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationSessionResponse getConversationById(String id) {
        ConversationSession session = findSessionOrThrow(id);
        List<ConversationMessageResponse> messages = messageRepository
                .findByConversation_IdOrderBySentAtAsc(session.getId())
                .stream()
                .map(this::toMessageResponse)
                .toList();
        return toSessionResponse(session, messages);
    }

    @Override
    @Transactional
    public ConversationSessionResponse markAsRead(String id) {
        ConversationSession session = findSessionOrThrow(id);
        session.setUnreadCount(0);
        session = conversationRepository.save(session);
        List<ConversationMessageResponse> messages = messageRepository
                .findByConversation_IdOrderBySentAtAsc(session.getId())
                .stream()
                .map(this::toMessageResponse)
                .toList();
        return toSessionResponse(session, messages);
    }

    @Override
    @Transactional
    public ConversationSessionResponse updateStatus(String id, UpdateConversationStatusRequest request) {
        ConversationSession session = findSessionOrThrow(id);
        session.setStatus(request.getStatus());
        if (request.getAssignedTo() != null && !request.getAssignedTo().isBlank()) {
            session.setAssignedTo(request.getAssignedTo().trim());
        }
        session = conversationRepository.save(session);
        List<ConversationMessageResponse> messages = messageRepository
                .findByConversation_IdOrderBySentAtAsc(session.getId())
                .stream()
                .map(this::toMessageResponse)
                .toList();
        return toSessionResponse(session, messages);
    }

    @Override
    @Transactional
    public ConversationMessageResponse appendMessage(String conversationId, AppendConversationMessageRequest request) {
        ConversationSession session = findSessionOrThrow(conversationId);
        LocalDateTime now = LocalDateTime.now();
        String trimmedText = request.getMessageText().trim();

        String senderName = request.getSenderName();
        if (senderName == null || senderName.isBlank()) {
            senderName = switch (request.getSenderType()) {
                case CUSTOMER -> session.getCustomerName();
                case STAFF -> {
                    String currentUser = SecurityUtils.getCurrentUsername();
                    yield currentUser != null && !currentUser.isBlank() ? currentUser : "Nhân viên VOIE";
                }
                case SYSTEM -> "Hệ thống";
            };
        } else {
            senderName = senderName.trim();
        }

        ConversationMessage saved = messageRepository.save(ConversationMessage.builder()
                .conversation(session)
                .senderType(request.getSenderType())
                .senderName(senderName)
                .messageText(trimmedText)
                .intent(trimToNull(request.getIntent()))
                .isAiSuggested(Boolean.TRUE.equals(request.getIsAiSuggested()))
                .sentAt(now)
                .build());

        session.setLastMessageAt(now);
        session.setLastMessagePreview(truncate(trimmedText, 240));
        if (request.getSenderType() == MessageSenderType.CUSTOMER) {
            int unread = session.getUnreadCount() != null ? session.getUnreadCount() : 0;
            session.setUnreadCount(unread + 1);
            if (session.getStatus() == ConversationStatus.CLOSED) {
                session.setStatus(ConversationStatus.OPEN);
            }
            tryAttachCustomerByText(session, trimmedText);
        } else if (request.getSenderType() == MessageSenderType.STAFF) {
            session.setUnreadCount(0);
            if (session.getStatus() == ConversationStatus.OPEN) {
                session.setStatus(ConversationStatus.IN_PROGRESS);
            }
        }
        conversationRepository.save(session);

        return toMessageResponse(saved);
    }

    @Override
    @Transactional
    public ConversationAiWorkspaceResponse runAiAssist(
            String conversationId,
            List<String> selectedMessageIds,
            boolean useLlm,
            LlmOptionsRequest llmOptions) {
        ConversationSession session = findSessionOrThrow(conversationId);
        List<ConversationMessage> allMessages = messageRepository.findByConversation_IdOrderBySentAtAsc(session.getId());

        List<ConversationMessage> targetMessages;
        if (selectedMessageIds != null && !selectedMessageIds.isEmpty()) {
            Set<String> selectedSet = new HashSet<>(selectedMessageIds);
            targetMessages = allMessages.stream()
                    .filter(msg -> selectedSet.contains(msg.getId()))
                    .toList();
        } else {
            targetMessages = allMessages;
        }

        if (targetMessages.isEmpty()) {
            throw new BadRequestException(
                    "Vui lòng chọn hoặc nhập ít nhất 1 tin nhắn trong hội thoại để AI hỗ trợ",
                    ErrorCode.EXT_001);
        }

        List<TurnInputRequest> turns = targetMessages.stream()
                .map(msg -> TurnInputRequest.builder()
                        .id(msg.getId())
                        .sender(msg.getSenderType().name())
                        .text(msg.getMessageText())
                        .build())
                .toList();

        MultiTurnExtractResponse m3Extraction = extractionService.extractTurns(ExtractTurnsRequest.builder()
                .turns(turns)
                .method(ExtractionMethod.M3_hybrid_ner_norm)
                .useLlm(useLlm)
                .llm(llmOptions)
                .build());

        ConversationAiAssistResponse llmAssist = llmAssistantService.assistConversation(
                AssistConversationRequest.builder()
                        .conversationId(session.getId())
                        .customerName(session.getCustomerName())
                        .turns(turns)
                        .useLlm(useLlm)
                        .llm(llmOptions)
                        .build(),
                m3Extraction
        );

        session.setAiSummary(truncate(llmAssist.getConversationSummary(), 2000));
        session.setAiLastIntent(truncate(llmAssist.getUnderstoodIntent(), 50));
        session.setAiSuggestedReply(truncate(llmAssist.getSuggestedReply(), 2000));
        session.setLastExtractedJson(serializeExtractionSafely(m3Extraction));

        if (m3Extraction.getFields() != null) {
            FieldResultResponse phoneField = m3Extraction.getFields().get("PHONE");
            if (phoneField != null
                    && phoneField.getStatus() == FieldStatus.FOUND
                    && phoneField.getValue() != null) {
                tryAttachCustomerByPhone(session, phoneField.getValue());
            }
        }

        session = conversationRepository.save(session);
        List<ConversationMessageResponse> messageResponses = allMessages.stream()
                .map(this::toMessageResponse)
                .toList();

        return ConversationAiWorkspaceResponse.builder()
                .conversation(toSessionResponse(session, messageResponses))
                .llmAssist(llmAssist)
                .m3Extraction(m3Extraction)
                .build();
    }

    private ConversationSession findSessionOrThrow(String id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy phiên hội thoại", ErrorCode.COM_004));
    }

    private void tryAttachCustomerByText(ConversationSession session, String text) {
        if (session.getCustomer() != null || text == null) {
            return;
        }
        Matcher matcher = PHONE_SNIPPET_PATTERN.matcher(text);
        while (matcher.find()) {
            String normalized = TextUtils.normalizePhone(matcher.group());
            if (TextUtils.isValidVnPhone(normalized)) {
                tryAttachCustomerByPhone(session, normalized);
                if (session.getCustomer() != null) {
                    return;
                }
            }
        }
    }

    private void tryAttachCustomerByPhone(ConversationSession session, String rawPhone) {
        if (session.getCustomer() != null) {
            return;
        }
        String normalized = TextUtils.normalizePhone(rawPhone);
        if (!TextUtils.isValidVnPhone(normalized)) {
            return;
        }
        Optional<Customer> matched = customerRepository.findByPhone(normalized);
        matched.ifPresent(session::setCustomer);
    }

    private String serializeExtractionSafely(MultiTurnExtractResponse m3Extraction) {
        try {
            return truncate(objectMapper.writeValueAsString(m3Extraction), 4000);
        } catch (Exception ex) {
            log.warn("Could not serialize m3 extraction snapshot: {}", ex.getMessage());
            return null;
        }
    }

    private ConversationSessionResponse toSessionResponse(
            ConversationSession session,
            List<ConversationMessageResponse> messages) {
        return ConversationSessionResponse.builder()
                .id(session.getId())
                .channel(session.getChannel())
                .externalThreadId(session.getExternalThreadId())
                .customerId(session.getCustomer() != null ? session.getCustomer().getId() : null)
                .customerName(session.getCustomerName())
                .status(session.getStatus())
                .assignedTo(session.getAssignedTo())
                .linkedDraftOrderId(session.getLinkedDraftOrder() != null ? session.getLinkedDraftOrder().getId() : null)
                .linkedDraftOrderCode(session.getLinkedDraftOrder() != null ? session.getLinkedDraftOrder().getOrderCode() : null)
                .unreadCount(session.getUnreadCount())
                .lastMessagePreview(session.getLastMessagePreview())
                .aiSummary(session.getAiSummary())
                .aiLastIntent(session.getAiLastIntent())
                .aiSuggestedReply(session.getAiSuggestedReply())
                .lastExtractedJson(session.getLastExtractedJson())
                .lastMessageAt(session.getLastMessageAt())
                .messages(messages)
                .build();
    }

    private ConversationMessageResponse toMessageResponse(ConversationMessage msg) {
        return ConversationMessageResponse.builder()
                .id(msg.getId())
                .senderType(msg.getSenderType())
                .senderName(msg.getSenderName())
                .messageText(msg.getMessageText())
                .intent(msg.getIntent())
                .externalMessageId(msg.getExternalMessageId())
                .isAiSuggested(msg.getIsAiSuggested())
                .sentAt(msg.getSentAt())
                .build();
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, Math.max(0, maxLen - 3)) + "...";
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
