package com.example.voie.service.impl;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.ConversationMessage;
import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.Customer;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.PostComment;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.request.AppendConversationMessageRequest;
import com.example.voie.entity.dto.request.AssistConversationRequest;
import com.example.voie.entity.dto.request.CreateConversationRequest;
import com.example.voie.entity.dto.request.ExtractTurnsRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.OpenShopInboxRequest;
import com.example.voie.entity.dto.request.SendShopInboxMessageRequest;
import com.example.voie.entity.dto.request.TurnInputRequest;
import com.example.voie.entity.dto.request.UpdateConversationStatusRequest;
import com.example.voie.entity.dto.response.ConversationAiAssistResponse;
import com.example.voie.entity.dto.response.ConversationAiWorkspaceResponse;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.ExtractionWarningResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.LineOrderItemResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.ShopInboxSessionResponse;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.ExtractionMethod;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.entity.enums.MessageSenderType;
import com.example.voie.entity.enums.OrderStatus;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.mapper.ConversationMapper;
import com.example.voie.nlp.CatalogVariantResolver;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.ConversationMessageRepository;
import com.example.voie.repository.ConversationSessionRepository;
import com.example.voie.repository.CustomerRepository;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.repository.SalePostRepository;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private final DraftOrderRepository draftOrderRepository;
    private final PostCommentRepository postCommentRepository;
    private final SalePostRepository salePostRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final CatalogColorRepository catalogColorRepository;
    private final CatalogVariantResolver variantResolver;
    private final ExtractionService extractionService;
    private final LlmAssistantService llmAssistantService;
    private final ConversationMapper conversationMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ConversationSessionResponse> getConversations(
            ConversationStatus status,
            boolean activeOnly,
            String keyword,
            Pageable pageable) {
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        boolean effectiveActiveOnly = status == null && activeOnly;
        Page<ConversationSession> page =
                conversationRepository.searchConversations(status, effectiveActiveOnly, normalizedKeyword, pageable);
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
                .currentOrderRound(1)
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
                    .orderRound(resolveActiveRound(session))
                    .sentAt(now)
                    .build();
            messageRepository.save(firstMessage);

            session.setUnreadCount(1);
            session.setLastMessagePreview(truncate(text, 240));
            tryAttachCustomerByText(session, text);
            session = conversationRepository.save(session);
        }

        List<ConversationMessageResponse> messages = messageRepository
                .findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId())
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
                .findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId())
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
                .findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId())
                .stream()
                .map(this::toMessageResponse)
                .toList();
        return toSessionResponse(session, messages);
    }

    @Override
    @Transactional
    public ConversationSessionResponse updateStatus(String id, UpdateConversationStatusRequest request) {
        ConversationSession session = findSessionOrThrow(id);
        boolean reopeningToActive = (request.getStatus() == ConversationStatus.OPEN
                || request.getStatus() == ConversationStatus.IN_PROGRESS)
                && (session.getStatus() == ConversationStatus.CLOSED
                || isTerminalOrder(session.getLinkedDraftOrder()));
        if (reopeningToActive) {
            advanceOrderRoundForReopenedThread(session, LocalDateTime.now());
        }
        session.setStatus(request.getStatus());
        if (request.getAssignedTo() != null && !request.getAssignedTo().isBlank()) {
            session.setAssignedTo(request.getAssignedTo().trim());
        }
        session = conversationRepository.save(session);
        List<ConversationMessageResponse> messages = messageRepository
                .findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId())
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

        if (request.getSenderType() == MessageSenderType.CUSTOMER
                && (session.getStatus() == ConversationStatus.CLOSED
                || isTerminalOrder(session.getLinkedDraftOrder()))) {
            advanceOrderRoundForReopenedThread(session, now);
        }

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
                .orderRound(resolveActiveRound(session))
                .sentAt(now)
                .build());

        session.setLastMessageAt(now);
        session.setLastMessagePreview(truncate(trimmedText, 240));
        if (request.getSenderType() == MessageSenderType.CUSTOMER) {
            int unread = session.getUnreadCount() != null ? session.getUnreadCount() : 0;
            session.setUnreadCount(unread + 1);
            if (session.getStatus() == ConversationStatus.CLOSED
                    || session.getStatus() == ConversationStatus.CONVERTED_TO_ORDER) {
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
        List<ConversationMessage> allMessages = messageRepository.findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId());
        int activeRound = resolveActiveRound(session);
        List<ConversationMessage> roundMessages = allMessages.stream()
                .filter(msg -> (msg.getOrderRound() == null ? 1 : msg.getOrderRound()) == activeRound)
                .toList();

        List<ConversationMessage> targetMessages;
        if (selectedMessageIds != null && !selectedMessageIds.isEmpty()) {
            Set<String> selectedSet = new HashSet<>(selectedMessageIds);
            List<ConversationMessage> filteredSelected = roundMessages.stream()
                    .filter(msg -> selectedSet.contains(msg.getId()))
                    .toList();
            targetMessages = !filteredSelected.isEmpty() ? filteredSelected : roundMessages;
        } else {
            targetMessages = roundMessages;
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

        applyInheritedPostProductAndValidateVariants(session, turns, m3Extraction);
        SalePost inheritedPost = resolveInheritedPost(session);
        DraftOrder referencedOrder = resolveReferencedOrder(session);

        ConversationAiAssistResponse llmAssist = llmAssistantService.assistConversation(
                AssistConversationRequest.builder()
                        .conversationId(session.getId())
                        .customerName(session.getCustomerName())
                        .turns(turns)
                        .useLlm(useLlm)
                        .llm(llmOptions)
                        .postTitle(inheritedPost != null ? inheritedPost.getTitle() : null)
                        .postContent(inheritedPost != null ? inheritedPost.getContent() : null)
                        .postPriceVnd(inheritedPost != null ? inheritedPost.getPriceVnd() : null)
                        .existingOrderId(referencedOrder != null ? referencedOrder.getId() : null)
                        .existingOrderCode(referencedOrder != null ? referencedOrder.getOrderCode() : null)
                        .existingOrderStatus(referencedOrder != null && referencedOrder.getStatus() != null
                                ? referencedOrder.getStatus().name()
                                : null)
                        .existingOrderItemsSummary(referencedOrder != null
                                ? conversationMapper.summarizeOrder(referencedOrder)
                                : null)
                        .existingCustomerName(referencedOrder != null ? referencedOrder.getCustomerName() : null)
                        .existingPhone(referencedOrder != null ? referencedOrder.getPhone() : null)
                        .existingShippingAddress(referencedOrder != null ? referencedOrder.getShippingAddress() : null)
                        .existingTotalAmountVnd(referencedOrder != null ? referencedOrder.getTotalAmountVnd() : null)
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

    @Override
    @Transactional
    public ConversationSessionResponse openOrReuseConversationFromComment(SalePost post, PostComment comment) {
        ConversationSession session = ensureCommentConversationEntity(post, comment);
        return getConversationById(session.getId());
    }

    @Override
    @Transactional
    public void syncCommentReplyToConversation(PostComment comment, String replyText) {
        if (comment == null || replyText == null || replyText.isBlank()) {
            return;
        }
        String threadKey = "POST-CMT-" + comment.getId();
        conversationRepository.findByExternalThreadId(threadKey).ifPresent(session ->
                appendApprovedCommentReplyIfMissing(session, replyText, comment.getRepliedAt())
        );
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse openOrGetCommentShopInbox(SalePost post, PostComment comment) {
        ConversationSession session = ensureCommentConversationEntity(post, comment);
        return toShopInboxResponse(session, post, comment.getId(), null);
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse sendCommentShopInboxMessage(
            SalePost post,
            PostComment comment,
            SendShopInboxMessageRequest request) {
        ConversationSession session = ensureCommentConversationEntity(post, comment);
        session = appendCustomerTurnAndRunAi(session, post, request.getAuthorName(), request.getMessageText());
        return toShopInboxResponse(session, post, comment.getId(), null);
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse openOrGetDirectShopInbox(SalePost post, OpenShopInboxRequest request) {
        String cleanToken = normalizeThreadToken(request != null ? request.getThreadToken() : null);
        if (cleanToken == null) {
            cleanToken = generateThreadToken();
        }
        String customerName = request != null ? trimToNull(request.getCustomerName()) : null;
        ConversationSession session = ensureDirectShopConversationEntity(post, cleanToken, customerName);

        String initialMsg = request != null ? trimToNull(request.getInitialMessage()) : null;
        if (initialMsg != null) {
            session = appendCustomerTurnAndRunAi(session, post, customerName, initialMsg);
        }
        return toShopInboxResponse(session, post, null, cleanToken);
    }

    @Override
    @Transactional(readOnly = true)
    public ShopInboxSessionResponse getDirectShopInbox(SalePost post, String threadToken) {
        String cleanToken = normalizeThreadToken(threadToken);
        if (cleanToken == null) {
            throw new BadRequestException("Thiếu mã phiên chat Inbox", ErrorCode.COM_013);
        }
        String threadKey = buildDirectThreadKey(post.getId(), cleanToken);
        ConversationSession session = conversationRepository.findByExternalThreadId(threadKey)
                .orElseThrow(() -> new NotFoundException("Chưa tìm thấy phiên chat Inbox này", ErrorCode.COM_004));
        return toShopInboxResponse(session, post, null, cleanToken);
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse sendDirectShopInboxMessage(SalePost post, SendShopInboxMessageRequest request) {
        String cleanToken = normalizeThreadToken(request.getThreadToken());
        if (cleanToken == null) {
            cleanToken = generateThreadToken();
        }
        ConversationSession session = ensureDirectShopConversationEntity(
                post,
                cleanToken,
                trimToNull(request.getAuthorName())
        );
        session = appendCustomerTurnAndRunAi(session, post, request.getAuthorName(), request.getMessageText());
        return toShopInboxResponse(session, post, null, cleanToken);
    }

    private ConversationSession ensureCommentConversationEntity(SalePost post, PostComment comment) {
        String threadKey = "POST-CMT-" + comment.getId();
        Optional<ConversationSession> existingOpt = conversationRepository.findByExternalThreadId(threadKey);
        if (existingOpt.isPresent()) {
            ConversationSession existing = existingOpt.get();
            boolean changed = false;
            boolean canSyncOriginalCommentOrder = resolveActiveRound(existing) == 1
                    && existing.getStatus() != ConversationStatus.CLOSED
                    && !isTerminalOrder(comment.getDraftOrder());
            if (existing.getLinkedDraftOrder() == null && comment.getDraftOrder() != null && canSyncOriginalCommentOrder) {
                existing.setLinkedDraftOrder(comment.getDraftOrder());
                ConversationStatus mappedStatus = mapConversationStatusForOrder(comment.getDraftOrder());
                if (mappedStatus != null) {
                    existing.setStatus(mappedStatus);
                }
                existing = conversationRepository.save(existing);
                changed = true;
            }
            if (comment.getReplyStatus() == CommentReplyStatus.REPLIED
                    && comment.getAiReplyText() != null
                    && !comment.getAiReplyText().isBlank()
                    && resolveActiveRound(existing) == 1) {
                boolean added = appendApprovedCommentReplyIfMissing(
                        existing,
                        comment.getAiReplyText(),
                        comment.getRepliedAt()
                );
                if (added) {
                    changed = true;
                }
            }
            if (changed || existing.getAiSuggestedReply() == null
                    || existing.getAiSuggestedReply().contains("nhiều dòng áo")) {
                tryRunAiAssistSafely(existing.getId(), false);
                return findSessionOrThrow(existing.getId());
            }
            return existing;
        }

        LocalDateTime now = LocalDateTime.now();
        DraftOrder linkedOrder = comment.getDraftOrder();
        ConversationStatus initialStatus = linkedOrder != null
                ? mapConversationStatusForOrder(linkedOrder)
                : ConversationStatus.IN_PROGRESS;
        String channel = comment.getPlatform() == PostPlatform.FACEBOOK ? "FACEBOOK" : "PANCAKE";
        String customerName = comment.getAuthorName() != null && !comment.getAuthorName().isBlank()
                ? comment.getAuthorName().trim()
                : "Khách bình luận";

        boolean hasApprovedReply = comment.getReplyStatus() == CommentReplyStatus.REPLIED
                && comment.getAiReplyText() != null
                && !comment.getAiReplyText().isBlank();
        String previewText = hasApprovedReply ? comment.getAiReplyText() : comment.getCommentText();

        ConversationSession session = ConversationSession.builder()
                .channel(channel)
                .externalThreadId(threadKey)
                .customerName(customerName)
                .status(initialStatus)
                .assignedTo(SecurityUtils.getCurrentUsername())
                .linkedDraftOrder(linkedOrder)
                .unreadCount(0)
                .currentOrderRound(1)
                .lastMessageAt(now)
                .lastMessagePreview(truncate(previewText, 240))
                .build();

        if (linkedOrder != null && linkedOrder.getPhone() != null) {
            tryAttachCustomerByPhone(session, linkedOrder.getPhone());
        }
        tryAttachCustomerByText(session, comment.getCommentText());
        session = conversationRepository.save(session);

        String postContextText = "Chuyển từ bài đăng " + post.getPostCode() + ": "
                + (post.getProduct() != null ? post.getProduct().getName() : post.getTitle());
        messageRepository.save(ConversationMessage.builder()
                .conversation(session)
                .senderType(MessageSenderType.SYSTEM)
                .senderName("VOIE Sale Posts")
                .messageText(truncate(postContextText, 4000))
                .isAiSuggested(false)
                .orderRound(1)
                .sentAt(now.minusSeconds(2))
                .build());

        messageRepository.save(ConversationMessage.builder()
                .conversation(session)
                .senderType(MessageSenderType.CUSTOMER)
                .senderName(customerName)
                .messageText(truncate(comment.getCommentText(), 4000))
                .intent(comment.getIntent() != null ? comment.getIntent().name() : null)
                .isAiSuggested(false)
                .orderRound(1)
                .sentAt(now.minusSeconds(1))
                .build());

        if (hasApprovedReply) {
            messageRepository.save(ConversationMessage.builder()
                    .conversation(session)
                    .senderType(MessageSenderType.STAFF)
                    .senderName("VOIE Shop")
                    .messageText(truncate(comment.getAiReplyText(), 4000))
                    .isAiSuggested(true)
                    .orderRound(1)
                    .sentAt(now)
                    .build());
        }

        tryRunAiAssistSafely(session.getId(), false);
        return findSessionOrThrow(session.getId());
    }

    private ConversationSession ensureDirectShopConversationEntity(
            SalePost post,
            String threadToken,
            String customerName) {
        String threadKey = buildDirectThreadKey(post.getId(), threadToken);
        Optional<ConversationSession> existingOpt = conversationRepository.findByExternalThreadId(threadKey);
        if (existingOpt.isPresent()) {
            ConversationSession existing = existingOpt.get();
            if (customerName != null && ("Khách VOIE Shop".equals(existing.getCustomerName())
                    || "Khách hàng".equals(existing.getCustomerName()))) {
                existing.setCustomerName(customerName);
                existing = conversationRepository.save(existing);
            }
            ensureDirectWelcomeTurnIfEmpty(existing, post);
            return findSessionOrThrow(existing.getId());
        }

        LocalDateTime now = LocalDateTime.now();
        String resolvedCustomer = customerName != null ? customerName : "Khách VOIE Shop";
        String postContextText = "Khách nhắn Inbox từ bài đăng " + post.getPostCode() + ": "
                + (post.getProduct() != null ? post.getProduct().getName() : post.getTitle());

        ConversationSession session = conversationRepository.save(ConversationSession.builder()
                .channel("PANCAKE")
                .externalThreadId(threadKey)
                .customerName(resolvedCustomer)
                .status(ConversationStatus.OPEN)
                .unreadCount(0)
                .currentOrderRound(1)
                .lastMessageAt(now)
                .lastMessagePreview(truncate(postContextText, 240))
                .build());

        messageRepository.save(ConversationMessage.builder()
                .conversation(session)
                .senderType(MessageSenderType.SYSTEM)
                .senderName("VOIE Store")
                .messageText(truncate(postContextText, 4000))
                .isAiSuggested(false)
                .orderRound(1)
                .sentAt(now.minusSeconds(1))
                .build());

        ensureDirectWelcomeTurnIfEmpty(session, post);
        return findSessionOrThrow(session.getId());
    }

    private void ensureDirectWelcomeTurnIfEmpty(ConversationSession session, SalePost post) {
        List<ConversationMessage> current = messageRepository.findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId());
        boolean hasHumanOrStaffTurn = current.stream()
                .anyMatch(msg -> msg.getSenderType() != MessageSenderType.SYSTEM);
        if (hasHumanOrStaffTurn) {
            return;
        }
        String productLabel = post.getProduct() != null ? post.getProduct().getName() : post.getTitle();
        String customerLabel = session.getCustomerName() != null && !"Khách VOIE Shop".equals(session.getCustomerName())
                ? " " + session.getCustomerName()
                : "";

        String welcomeText;
        if (post.getProduct() != null) {
            List<ProductVariant> variants = productVariantRepository.findByProduct_IdOrderByVariantSkuAsc(post.getProduct().getId());
            List<ProductVariant> inStockActive = variants.stream()
                    .filter(v -> Boolean.TRUE.equals(v.getActive())
                            && (v.getStockQuantity() == null || v.getStockQuantity() > 0))
                    .toList();
            if (inStockActive.isEmpty()) {
                welcomeText = String.format(
                        "Dạ chào%s, em là Trợ lý AI VOIE Shop! Rất tiếc mẫu %s (%s) hiện tạm hết toàn bộ phân loại sẵn hàng — anh/chị có thể nhắn tên mẫu khác hoặc để lại SĐT để shop tư vấn mẫu tương tự ngay ạ!",
                        customerLabel,
                        productLabel,
                        post.getPostCode()
                );
            } else {
                List<CatalogColor> allColors = catalogColorRepository.findAllByOrderByCodeAsc();
                List<String> availableLabels = variantResolver.formatAvailableVariantLabels(inStockActive, allColors);
                welcomeText = String.format(
                        "Dạ chào%s, em là Trợ lý AI VOIE Shop! Mẫu %s (%s) hiện còn sẵn: %s — anh/chị nhắn giúp em màu sắc, size áo hoặc SĐT & địa chỉ nhận hàng để shop tư vấn và lên đơn ngay ạ.",
                        customerLabel,
                        productLabel,
                        post.getPostCode(),
                        String.join(", ", availableLabels)
                );
            }
        } else {
            welcomeText = String.format(
                    "Dạ chào%s, em là Trợ lý AI VOIE Shop! Mình đang quan tâm mẫu %s (%s) — anh/chị nhắn giúp em màu sắc, size áo hoặc SĐT & địa chỉ nhận hàng để shop tư vấn và lên đơn ngay ạ.",
                    customerLabel,
                    productLabel,
                    post.getPostCode()
            );
        }
        LocalDateTime now = LocalDateTime.now();
        messageRepository.save(ConversationMessage.builder()
                .conversation(session)
                .senderType(MessageSenderType.STAFF)
                .senderName("Trợ lý AI VOIE")
                .messageText(welcomeText)
                .isAiSuggested(true)
                .orderRound(resolveActiveRound(session))
                .sentAt(now)
                .build());
        session.setLastMessageAt(now);
        session.setLastMessagePreview(truncate(welcomeText, 240));
        conversationRepository.save(session);
    }

    private boolean appendApprovedCommentReplyIfMissing(
            ConversationSession session,
            String replyText,
            LocalDateTime repliedAt) {
        String cleanReply = trimToNull(replyText);
        if (cleanReply == null || resolveActiveRound(session) > 1) {
            return false;
        }
        List<ConversationMessage> current = messageRepository.findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId());
        boolean alreadyPresent = current.stream()
                .anyMatch(msg -> msg.getSenderType() == MessageSenderType.STAFF
                        && cleanReply.equals(trimToNull(msg.getMessageText())));
        if (alreadyPresent) {
            return false;
        }

        LocalDateTime candidateTime = repliedAt != null ? repliedAt : LocalDateTime.now();
        if (!current.isEmpty()) {
            LocalDateTime lastSent = current.get(current.size() - 1).getSentAt();
            boolean hasLaterCustomerFollowUp = current.stream()
                    .skip(2)
                    .anyMatch(msg -> msg.getSenderType() == MessageSenderType.CUSTOMER);
            if (!hasLaterCustomerFollowUp && lastSent != null && !candidateTime.isAfter(lastSent)) {
                candidateTime = lastSent.plusSeconds(1);
            }
        }

        messageRepository.save(ConversationMessage.builder()
                .conversation(session)
                .senderType(MessageSenderType.STAFF)
                .senderName("VOIE Shop")
                .messageText(truncate(cleanReply, 4000))
                .isAiSuggested(true)
                .orderRound(1)
                .sentAt(candidateTime)
                .build());

        if (session.getLastMessageAt() == null || !candidateTime.isBefore(session.getLastMessageAt())) {
            session.setLastMessageAt(candidateTime);
            session.setLastMessagePreview(truncate(cleanReply, 240));
            conversationRepository.save(session);
        }
        return true;
    }

    private ConversationSession appendCustomerTurnAndRunAi(
            ConversationSession session,
            SalePost post,
            String authorName,
            String messageText) {
        String cleanAuthor = trimToNull(authorName);
        if (cleanAuthor != null && ("Khách VOIE Shop".equals(session.getCustomerName())
                || "Khách hàng".equals(session.getCustomerName()))) {
            session.setCustomerName(cleanAuthor);
            session = conversationRepository.save(session);
        }

        AppendConversationMessageRequest msgReq = new AppendConversationMessageRequest();
        msgReq.setSenderType(MessageSenderType.CUSTOMER);
        msgReq.setSenderName(cleanAuthor != null ? cleanAuthor : session.getCustomerName());
        msgReq.setMessageText(messageText);
        msgReq.setIsAiSuggested(false);
        appendMessage(session.getId(), msgReq);

        try {
            ConversationAiWorkspaceResponse workspace = runAiAssist(session.getId(), null, true, null);
            String aiReply = workspace != null && workspace.getLlmAssist() != null
                    ? trimToNull(workspace.getLlmAssist().getSuggestedReply())
                    : null;
            boolean urgentStockOrCatalogReply = workspace != null && (
                    (workspace.getM3Extraction() != null && Boolean.TRUE.equals(workspace.getM3Extraction().getOutOfStock()))
                    || (workspace.getLlmAssist() != null && (
                            "OUT_OF_STOCK_NOTICE".equals(workspace.getLlmAssist().getReplyMode())
                            || "OUT_OF_CATALOG".equals(workspace.getLlmAssist().getUnderstoodIntent())
                    ))
            );
            boolean autoReplyEnabled = post == null
                    || Boolean.TRUE.equals(post.getAutoReplyEnabled())
                    || urgentStockOrCatalogReply;
            if (aiReply != null && autoReplyEnabled) {
                ConversationSession refreshed = findSessionOrThrow(session.getId());
                LocalDateTime replyAt = LocalDateTime.now();
                messageRepository.save(ConversationMessage.builder()
                        .conversation(refreshed)
                        .senderType(MessageSenderType.STAFF)
                        .senderName("Trợ lý AI VOIE")
                        .messageText(truncate(aiReply, 4000))
                        .isAiSuggested(true)
                        .orderRound(resolveActiveRound(refreshed))
                        .sentAt(replyAt)
                        .build());
                refreshed.setLastMessageAt(replyAt);
                refreshed.setLastMessagePreview(truncate(aiReply, 240));
                conversationRepository.save(refreshed);
            }
        } catch (Exception ex) {
            log.warn("Auto AI assist/reply skipped for conversation {}: {}", session.getId(), ex.getMessage());
        }
        return findSessionOrThrow(session.getId());
    }

    private void applyInheritedPostProductAndValidateVariants(
            ConversationSession session,
            List<TurnInputRequest> turns,
            MultiTurnExtractResponse m3Extraction) {
        if (m3Extraction == null) {
            return;
        }
        Map<String, FieldResultResponse> fields = m3Extraction.getFields() != null
                ? new LinkedHashMap<>(m3Extraction.getFields())
                : new LinkedHashMap<>();
        FieldResultResponse currentItem = fields.get("ITEM");

        SalePost inheritedPost = resolveInheritedPost(session);
        Product inheritedProduct = inheritedPost != null ? inheritedPost.getProduct() : null;
        Integer inheritedPostPrice = inheritedPost != null ? inheritedPost.getPriceVnd() : null;
        DraftOrderItem fallbackOrderItem = resolveLinkedOrderFirstItem(session);
        String resolvedSku = inheritedProduct != null
                ? inheritedProduct.getSku()
                : (fallbackOrderItem != null ? fallbackOrderItem.getSku() : null);
        String resolvedName = inheritedProduct != null
                ? inheritedProduct.getName()
                : (fallbackOrderItem != null ? fallbackOrderItem.getRawProductText() : null);
        String resolvedCat = inheritedProduct != null && inheritedProduct.getCategory() != null
                ? inheritedProduct.getCategory().getCategoryCode()
                : (fallbackOrderItem != null ? fallbackOrderItem.getCategoryCode() : null);

        List<LineOrderItemResponse> lineItems = m3Extraction.getLineItems() != null
                ? new ArrayList<>(m3Extraction.getLineItems())
                : new ArrayList<>();

        boolean blockPostInheritance = Boolean.TRUE.equals(m3Extraction.getReturnIntentDetected())
                || Boolean.TRUE.equals(m3Extraction.getExchangeIntentDetected());
        if (!blockPostInheritance
                && (currentItem == null || currentItem.getStatus() != FieldStatus.FOUND)
                && (currentItem == null || currentItem.getStatus() != FieldStatus.OUT_OF_CATALOG)
                && resolvedSku != null && resolvedName != null) {
            fields.put("ITEM", FieldResultResponse.builder()
                    .status(FieldStatus.FOUND)
                    .value(resolvedName)
                    .normalizedValue(resolvedSku)
                    .build());
            m3Extraction.setFields(fields);

            if (lineItems.isEmpty()) {
                FieldResultResponse color = fields.get("ATTR_COLOR");
                FieldResultResponse size = fields.get("ATTR_SIZE");
                FieldResultResponse qty = fields.get("QTY");
                Integer qtyVal = parseIntegerField(qty);
                lineItems.add(LineOrderItemResponse.builder()
                        .lineNo(1)
                        .sku(resolvedSku)
                        .categoryCode(resolvedCat)
                        .rawProductText(resolvedName)
                        .item(resolvedName)
                        .itemStatus(FieldStatus.FOUND)
                        .attrColor(color != null ? color.getValue() : null)
                        .colorStatus(color != null ? color.getStatus() : FieldStatus.MISSING)
                        .attrSize(size != null ? size.getValue() : null)
                        .sizeStatus(size != null ? size.getStatus() : FieldStatus.MISSING)
                        .qty(qtyVal)
                        .qtyStatus(qtyVal != null && qtyVal > 0 ? FieldStatus.FOUND : FieldStatus.MISSING)
                        .build());
            } else {
                for (LineOrderItemResponse line : lineItems) {
                    if (line.getItemStatus() != FieldStatus.FOUND && line.getSku() == null) {
                        line.setSku(resolvedSku);
                        line.setCategoryCode(resolvedCat);
                        line.setRawProductText(resolvedName);
                        line.setItem(resolvedName);
                        line.setItemStatus(FieldStatus.FOUND);
                    }
                }
            }
        }

        String latestCustomerText = extractLatestCustomerText(turns);
        String fallbackUnlistedColor = variantResolver.detectExplicitUnlistedColor(latestCustomerText);
        String fallbackUnlistedSize = variantResolver.detectExplicitUnlistedSize(latestCustomerText);

        boolean anyOutOfStock = lineItems.isEmpty() && Boolean.TRUE.equals(m3Extraction.getOutOfStock());
        int totalKnown = 0;
        boolean hasPriced = false;
        List<ExtractionWarningResponse> warnings = m3Extraction.getWarnings() != null
                ? new ArrayList<>(m3Extraction.getWarnings())
                : new ArrayList<>();

        for (LineOrderItemResponse line : lineItems) {
            Product lineProduct = null;
            if (line.getSku() != null && !line.getSku().isBlank()) {
                if (inheritedProduct != null && line.getSku().equalsIgnoreCase(inheritedProduct.getSku())) {
                    lineProduct = inheritedProduct;
                } else {
                    lineProduct = productRepository.findBySkuWithCategory(line.getSku()).orElse(inheritedProduct);
                }
            } else if (line.getItemStatus() != FieldStatus.OUT_OF_CATALOG) {
                lineProduct = inheritedProduct;
            }

            if (lineProduct != null) {
                String colorToCheck = firstNonBlank(line.getAttrColor(), line.getColorCode(), fallbackUnlistedColor);
                String sizeToCheck = firstNonBlank(line.getAttrSize(), line.getSizeCode(), fallbackUnlistedSize);
                CatalogVariantResolver.ResolvedVariantCheck check =
                        variantResolver.validateSelection(lineProduct, colorToCheck, sizeToCheck);

                if (!check.available()) {
                    line.setVariantId(null);
                    line.setVariantSku(null);
                    if (line.getUnitPriceVnd() == null || line.getUnitPriceVnd() <= 0) {
                        Integer fallbackPrice = variantResolver.resolveFallbackPriceFromProduct(lineProduct);
                        line.setUnitPriceVnd(fallbackPrice != null ? fallbackPrice : inheritedPostPrice);
                    }
                    line.setOutOfStock(true);
                    line.setStockWarning(check.unavailableReason());
                    anyOutOfStock = true;
                    addUniqueStockWarning(warnings, check.unavailableReason());
                } else if (check.matchedVariant() != null) {
                    ProductVariant matched = check.matchedVariant();
                    int qtyVal = line.getQty() != null && line.getQty() > 0 ? line.getQty() : 1;
                    int stock = matched.getStockQuantity() != null ? matched.getStockQuantity() : 0;
                    boolean insufficient = stock <= 0 || stock < qtyVal;
                    String warningMsg = null;
                    if (stock <= 0) {
                        warningMsg = "Biến thể " + matched.getVariantSku() + " hiện đã hết tồn kho (0 sản phẩm).";
                    } else if (stock < qtyVal) {
                        warningMsg = "Biến thể " + matched.getVariantSku() + " chỉ còn " + stock
                                + " sản phẩm (khách đặt " + qtyVal + ").";
                    }
                    line.setVariantId(matched.getId());
                    line.setVariantSku(matched.getVariantSku());
                    line.setCurrentStock(stock);
                    line.setUnitPriceVnd(matched.getPriceVnd());
                    line.setOutOfStock(insufficient);
                    line.setStockWarning(warningMsg);
                    if (insufficient) {
                        anyOutOfStock = true;
                        addUniqueStockWarning(warnings, warningMsg);
                    }
                } else {
                    line.setOutOfStock(false);
                    line.setStockWarning(null);
                    if (line.getUnitPriceVnd() == null || line.getUnitPriceVnd() <= 0) {
                        Integer suggested = check.suggestedPriceVnd();
                        if (suggested == null) {
                            suggested = variantResolver.resolveFallbackPriceFromProduct(lineProduct);
                        }
                        line.setUnitPriceVnd(suggested != null ? suggested : inheritedPostPrice);
                    }
                }
            } else if ((line.getUnitPriceVnd() == null || line.getUnitPriceVnd() <= 0) && inheritedPostPrice != null) {
                line.setUnitPriceVnd(inheritedPostPrice);
            }

            if (line.getUnitPriceVnd() != null && line.getQty() != null && line.getQty() > 0) {
                int lineTotal = line.getUnitPriceVnd() * line.getQty();
                line.setLineTotalVnd(lineTotal);
                totalKnown += lineTotal;
                hasPriced = true;
            }
        }

        m3Extraction.setLineItems(lineItems);
        m3Extraction.setOutOfStock(anyOutOfStock);
        m3Extraction.setWarnings(warnings);
        if (hasPriced) {
            m3Extraction.setEstimatedTotalVnd(totalKnown);
        }
        if (anyOutOfStock && "READY".equals(m3Extraction.getOrderStatus())) {
            m3Extraction.setOrderStatus("NEED_CONFIRM");
        } else if (!anyOutOfStock && !lineItems.isEmpty() && areAllCoreOrderFieldsFound(fields)) {
            m3Extraction.setOrderStatus("READY");
        }
    }

    private boolean areAllCoreOrderFieldsFound(Map<String, FieldResultResponse> fields) {
        if (fields == null || fields.isEmpty()) {
            return false;
        }
        for (String key : List.of("ITEM", "ATTR_COLOR", "ATTR_SIZE", "QTY", "PHONE", "ADDR")) {
            FieldResultResponse field = fields.get(key);
            if (field == null || field.getStatus() != FieldStatus.FOUND) {
                return false;
            }
        }
        return true;
    }

    private String extractLatestCustomerText(List<TurnInputRequest> turns) {
        if (turns == null || turns.isEmpty()) {
            return null;
        }
        for (int i = turns.size() - 1; i >= 0; i--) {
            TurnInputRequest turn = turns.get(i);
            if (turn != null && turn.getText() != null && !turn.getText().isBlank()
                    && (turn.getSender() == null || "CUSTOMER".equalsIgnoreCase(turn.getSender().trim()))) {
                return turn.getText();
            }
        }
        return null;
    }

    private Integer parseIntegerField(FieldResultResponse field) {
        if (field == null) {
            return null;
        }
        if (field.getNormalizedValue() instanceof Number n) {
            return n.intValue();
        }
        if (field.getValue() != null) {
            String digits = field.getValue().replaceAll("[^0-9]", "");
            if (!digits.isEmpty()) {
                try {
                    return Integer.parseInt(digits);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    private void addUniqueStockWarning(List<ExtractionWarningResponse> warnings, String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        boolean exists = warnings.stream()
                .anyMatch(w -> "STOCK".equals(w.getField()) && message.equals(w.getMessage()));
        if (!exists) {
            warnings.add(ExtractionWarningResponse.builder()
                    .field("STOCK")
                    .level("ERROR")
                    .status(FieldStatus.AMBIGUOUS)
                    .message(message)
                    .build());
        }
    }

    private SalePost resolveInheritedPost(ConversationSession session) {
        String threadId = session.getExternalThreadId();
        if (threadId == null || threadId.isBlank()) {
            return null;
        }
        if (threadId.startsWith("POST-CMT-")) {
            String commentId = threadId.substring("POST-CMT-".length());
            return postCommentRepository.findWithDetailsById(commentId)
                    .map(PostComment::getSalePost)
                    .orElse(null);
        }
        if (threadId.startsWith("SHOP-DIRECT-") && threadId.length() >= 48) {
            String postId = threadId.substring("SHOP-DIRECT-".length(), "SHOP-DIRECT-".length() + 36);
            return salePostRepository.findByIdWithProduct(postId)
                    .orElse(null);
        }
        return null;
    }

    private DraftOrder resolveReferencedOrder(ConversationSession session) {
        if (session == null) {
            return null;
        }
        if (session.getLinkedDraftOrder() != null) {
            return session.getLinkedDraftOrder();
        }
        if (session.getPreviousDraftOrder() != null) {
            return session.getPreviousDraftOrder();
        }
        if (session.getCustomer() != null && session.getCustomer().getPhone() != null) {
            return draftOrderRepository.findTopByPhoneOrderByCreatedAtDesc(session.getCustomer().getPhone())
                    .orElse(null);
        }
        return null;
    }

    private DraftOrderItem resolveLinkedOrderFirstItem(ConversationSession session) {
        DraftOrder order = session.getLinkedDraftOrder();
        if (order == null || isTerminalOrder(order) || order.getItems() == null || order.getItems().isEmpty()) {
            return null;
        }
        return order.getItems().stream()
                .filter(it -> it.getSku() != null && !it.getSku().isBlank())
                .findFirst()
                .orElse(null);
    }

    private void tryRunAiAssistSafely(String conversationId, boolean useLlm) {
        try {
            runAiAssist(conversationId, null, useLlm, null);
        } catch (Exception ex) {
            log.warn("Auto AI assist skipped for conversation {}: {}", conversationId, ex.getMessage());
        }
    }

    private ShopInboxSessionResponse toShopInboxResponse(
            ConversationSession session,
            SalePost post,
            String commentId,
            String threadToken) {
        List<ShopInboxSessionResponse.ShopInboxMessageItem> messages = messageRepository
                .findByConversation_IdOrderByOrderRoundAscSentAtAsc(session.getId())
                .stream()
                .map(msg -> ShopInboxSessionResponse.ShopInboxMessageItem.builder()
                        .id(msg.getId())
                        .senderType(msg.getSenderType())
                        .senderName(msg.getSenderName())
                        .messageText(msg.getMessageText())
                        .sentAt(msg.getSentAt())
                        .build())
                .toList();

        return ShopInboxSessionResponse.builder()
                .conversationId(session.getId())
                .threadToken(threadToken)
                .salePostId(post.getId())
                .commentId(commentId)
                .postCode(post.getPostCode())
                .postTitle(post.getTitle())
                .customerName(session.getCustomerName())
                .status(session.getStatus())
                .linkedDraftOrderCode(session.getLinkedDraftOrder() != null
                        ? session.getLinkedDraftOrder().getOrderCode()
                        : null)
                .messages(messages)
                .build();
    }

    private static String normalizeThreadToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return null;
        }
        String sanitized = rawToken.trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (sanitized.isEmpty()) {
            return null;
        }
        return sanitized.length() > 36 ? sanitized.substring(0, 36) : sanitized;
    }

    private static String generateThreadToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private static String buildDirectThreadKey(String postId, String token) {
        return "SHOP-DIRECT-" + postId + "-" + token;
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

    private ConversationStatus mapConversationStatusForOrder(DraftOrder order) {
        return conversationMapper.mapConversationStatusForOrder(order);
    }

    private ConversationSessionResponse toSessionResponse(
            ConversationSession session,
            List<ConversationMessageResponse> messages) {
        return conversationMapper.toSessionResponse(session, messages);
    }

    private ConversationMessageResponse toMessageResponse(ConversationMessage msg) {
        return conversationMapper.toMessageResponse(msg);
    }

    private int resolveActiveRound(ConversationSession session) {
        return conversationMapper.resolveActiveRound(session);
    }

    private boolean isTerminalOrder(DraftOrder order) {
        return conversationMapper.isTerminalOrder(order);
    }

    private void advanceOrderRoundForReopenedThread(ConversationSession session, LocalDateTime now) {
        int nextRound = resolveActiveRound(session) + 1;
        DraftOrder previousOrder = session.getLinkedDraftOrder();
        String dividerText;
        if (previousOrder != null) {
            String statusText = switch (previousOrder.getStatus()) {
                case CONFIRMED -> "Đã chốt đơn";
                case RETURN_REQUESTED -> "Yêu cầu trả hàng";
                case RETURNED -> "Đã trả hàng";
                case CANCELLED -> "Đã hủy đơn";
                case REJECTED -> "Đã từ chối";
                case PENDING_REVIEW -> "Trước đó";
            };
            dividerText = String.format("Đơn #%s (%s) đã kết thúc — bắt đầu lượt tư vấn / đơn hàng mới.",
                    previousOrder.getOrderCode(), statusText);
            session.setPreviousDraftOrder(previousOrder);
        } else {
            dividerText = "Bắt đầu lượt tư vấn / đơn hàng mới.";
        }

        session.setCurrentOrderRound(nextRound);
        session.setLinkedDraftOrder(null);
        session.setAiSummary(null);
        session.setAiLastIntent(null);
        session.setAiSuggestedReply(null);
        session.setLastExtractedJson(null);
        conversationRepository.save(session);

        messageRepository.save(ConversationMessage.builder()
                .conversation(session)
                .senderType(MessageSenderType.SYSTEM)
                .senderName("Hệ thống VOIE")
                .messageText(dividerText)
                .isAiSuggested(false)
                .orderRound(nextRound)
                .sentAt(now.minusNanos(100000))
                .build());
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
