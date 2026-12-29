package com.example.voie.service.impl;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.ChannelConfig;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.OrderEvidenceSpan;
import com.example.voie.entity.PostComment;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.request.ApproveCommentReplyRequest;
import com.example.voie.entity.dto.request.CreateDraftOrderRequest;
import com.example.voie.entity.dto.request.CreatePostCommentRequest;
import com.example.voie.entity.dto.request.CreateSalePostRequest;
import com.example.voie.entity.dto.request.DraftOrderItemRequest;
import com.example.voie.entity.dto.request.EvidenceSpanRequest;
import com.example.voie.entity.dto.request.ExtractRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.OpenShopInboxRequest;
import com.example.voie.entity.dto.request.RegenerateCommentReplyRequest;
import com.example.voie.entity.dto.request.SendShopInboxMessageRequest;
import com.example.voie.entity.dto.request.UpdateSalePostRequest;
import com.example.voie.entity.dto.response.ChannelStatusSummaryResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.ExtractResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.LineOrderItemResponse;
import com.example.voie.entity.dto.response.LlmStatusResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.PostCommentResponse;
import com.example.voie.entity.dto.response.PublicPostCommentResponse;
import com.example.voie.entity.dto.response.SalePostResponse;
import com.example.voie.entity.dto.response.ShopInboxSessionResponse;
import com.example.voie.entity.dto.response.SpanItemResponse;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.EntityLabel;
import com.example.voie.entity.enums.ExtractionMethod;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.entity.enums.OrderStatus;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.entity.enums.SpanSourceMode;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ConflictException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.mapper.SalePostCommentMapper;
import com.example.voie.nlp.CatalogVariantResolver;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.repository.SalePostRepository;
import com.example.voie.service.ConversationService;
import com.example.voie.service.DraftOrderService;
import com.example.voie.service.ExtractionService;
import com.example.voie.service.FacebookGraphService;
import com.example.voie.service.LlmAssistantService;
import com.example.voie.service.SalePostService;
import com.example.voie.utils.TextUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class SalePostServiceImpl implements SalePostService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final List<CommentReplyStatus> PENDING_WORK_STATUSES = List.of(
            CommentReplyStatus.PENDING,
            CommentReplyStatus.DRAFT_GENERATED,
            CommentReplyStatus.FAILED
    );
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_RAW_MESSAGE_LEN = 4000;
    private static final Pattern NON_SHIRT_QUAN_PATTERN = Pattern.compile("\\bquan(?!\\s+(tam|trong))\\b");
    private static final Pattern PHONE_CANDIDATE_PATTERN = Pattern.compile("(?:\\+?84|0)[\\d.\\-\\s]{8,13}\\d");

    private static final List<String> NON_SHIRT_CUES = List.of(
            "quan bo", "quan jean", "quan jeans", "quan tay", "quan au", "quan short",
            "quan jogger", "quan kaki", "quan dui", "vay", "chan vay", "dam",
            "giay", "dep", "tui xach", "balo", "that lung", "kinh mat", "dong ho",
            "mu luoi trai", "my pham"
    );

    private static final List<String> SHIRT_CUES = List.of(
            "ao", "thun", "phong", "polo", "so mi", "somi", "hoodie",
            "sweater", "khoac", "jacket", "ba lo", "tank", "cardigan", "blazer"
    );

    private static final List<String> ORDER_ACTION_CUES = List.of(
            "lay", "dat", "mua", "chot", "gui hang", "giao hang", "giao ve", "ship ve",
            "ship cho", "len don", "book", "order", "cho e", "cho em", "cho a", "cho anh",
            "cho c", "cho chi", "cho minh", "cho toi", "cho shop", "gui e", "gui em"
    );

    private static final List<String> INQUIRY_SKIP_CHO_CUES = List.of(
            "cho em hoi", "cho e hoi", "cho minh hoi", "cho toi hoi", "cho anh hoi", "cho chi hoi", "cho hoi"
    );

    private static final List<String> SHIPPING_INQUIRY_CUES = List.of(
            "freeship", "free ship", "phi ship", "gia ship", "ship bn", "ship bao nhieu", "tien ship"
    );

    private static final List<String> PRODUCT_INQUIRY_CUES = List.of(
            "gia", "bao nhieu", "bn", "con mau", "mau gi", "co mau", "con size",
            "size gi", "co size", "chat lieu", "vai", "mac vua", "chieu cao",
            "can nang", "tu van", "con hang", "con khong", "con ko", "con k", "nhieu tien"
    );

    private final SalePostRepository salePostRepository;
    private final PostCommentRepository postCommentRepository;
    private final ChannelConfigRepository channelConfigRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final CatalogColorRepository catalogColorRepository;
    private final CatalogSizeRepository catalogSizeRepository;
    private final CatalogVariantResolver variantResolver;
    private final ExtractionService extractionService;
    private final DraftOrderService draftOrderService;
    private final ConversationService conversationService;
    private final LlmAssistantService llmAssistantService;
    private final FacebookGraphService facebookGraphService;
    private final SalePostFacebookPublisher salePostFacebookPublisher;
    private final SalePostCommentMapper salePostCommentMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public SalePostResponse createPost(CreateSalePostRequest request) {
        String postCode = trimToNull(request.getPostCode());
        if (postCode != null) {
            postCode = postCode.toUpperCase(Locale.ROOT);
            if (salePostRepository.existsByPostCode(postCode)) {
                throw new ConflictException(ErrorCode.POST_002);
            }
        } else {
            postCode = generateUniquePostCode();
        }

        String externalPostId = trimToNull(request.getExternalPostId());
        PostPlatform effectivePlatform = request.getPlatform() != null ? request.getPlatform() : PostPlatform.INTERNAL;
        PostStatus effectiveStatus = request.getStatus() != null ? request.getStatus() : PostStatus.PUBLISHED;

        Product product = resolveOptionalProduct(request.getProductSku());
        if (Boolean.TRUE.equals(request.getPublishToFacebook())) {
            externalPostId = salePostFacebookPublisher.publishNewPost(
                    effectivePlatform,
                    effectiveStatus,
                    externalPostId,
                    request.getTitle(),
                    request.getContent(),
                    request.getPriceVnd(),
                    product
            );
        }

        if (externalPostId != null && salePostRepository.existsByExternalPostId(externalPostId)) {
            throw new ConflictException(ErrorCode.POST_002);
        }

        SalePost entity = SalePost.builder()
                .postCode(postCode)
                .externalPostId(externalPostId)
                .platform(effectivePlatform)
                .product(product)
                .title(request.getTitle().trim())
                .content(request.getContent().trim())
                .priceVnd(request.getPriceVnd())
                .autoReplyEnabled(request.getAutoReplyEnabled() != null ? request.getAutoReplyEnabled() : Boolean.TRUE)
                .autoCreateOrderEnabled(
                        request.getAutoCreateOrderEnabled() != null ? request.getAutoCreateOrderEnabled() : Boolean.TRUE)
                .status(effectiveStatus)
                .build();

        SalePost saved = salePostRepository.save(entity);
        return salePostCommentMapper.toPostResponse(saved, 0L);
    }

    @Override
    @Transactional
    public void deletePost(String id) {
        if (!salePostRepository.existsById(id)) {
            throw new NotFoundException(ErrorCode.POST_001);
        }
        postCommentRepository.clearParentLinksBySalePostId(id);
        postCommentRepository.deleteAllBySalePostId(id);
        SalePost post = salePostRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.POST_001));
        salePostRepository.delete(post);
        salePostRepository.flush();
    }

    @Override
    @Transactional
    public SalePostResponse updatePost(String id, UpdateSalePostRequest request) {
        SalePost post = salePostRepository.findByIdWithProduct(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.POST_001));

        if (request.getExternalPostId() != null) {
            String extId = trimToNull(request.getExternalPostId());
            if (extId != null && !extId.equals(post.getExternalPostId())
                    && salePostRepository.existsByExternalPostId(extId)) {
                throw new ConflictException(ErrorCode.POST_002);
            }
            post.setExternalPostId(extId);
        }
        if (request.getPlatform() != null) {
            post.setPlatform(request.getPlatform());
        }
        if (request.getProductSku() != null) {
            post.setProduct(resolveOptionalProduct(request.getProductSku()));
        }
        if (isNonBlank(request.getTitle())) {
            post.setTitle(request.getTitle().trim());
        }
        if (isNonBlank(request.getContent())) {
            post.setContent(request.getContent().trim());
        }
        if (request.getPriceVnd() != null) {
            post.setPriceVnd(request.getPriceVnd());
        }
        if (request.getAutoReplyEnabled() != null) {
            post.setAutoReplyEnabled(request.getAutoReplyEnabled());
        }
        if (request.getAutoCreateOrderEnabled() != null) {
            post.setAutoCreateOrderEnabled(request.getAutoCreateOrderEnabled());
        }
        if (request.getStatus() != null) {
            post.setStatus(request.getStatus());
        }

        SalePost saved = salePostRepository.save(post);
        String idSaved = saved.getId();
        return salePostCommentMapper.toPostResponse(
                saved,
                postCommentRepository.countBySalePostId(idSaved),
                postCommentRepository.countPendingBySalePostId(idSaved, PENDING_WORK_STATUSES),
                postCommentRepository.countOrderCommentsBySalePostId(idSaved)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SalePostResponse> getPosts(PostStatus status, PostPlatform platform, Pageable pageable) {
        return getPosts(status, platform, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SalePostResponse> getPosts(
            PostStatus status,
            PostPlatform platform,
            String queueFilter,
            Pageable pageable) {
        String normalizedQueue = isNonBlank(queueFilter) ? queueFilter.trim().toUpperCase(Locale.ROOT) : null;
        Page<SalePost> page = salePostRepository.findFilteredWithQueue(
                status, platform, normalizedQueue, PENDING_WORK_STATUSES, pageable);
        List<String> postIds = page.getContent().stream().map(SalePost::getId).toList();
        Map<String, Long> countMap = toCountMap(postCommentRepository.countBySalePostIds(postIds));
        Map<String, Long> pendingMap = toCountMap(
                postIds.isEmpty() ? Collections.emptyList()
                        : postCommentRepository.countPendingBySalePostIds(postIds, PENDING_WORK_STATUSES)
        );
        Map<String, Long> orderMap = toCountMap(
                postIds.isEmpty() ? Collections.emptyList()
                        : postCommentRepository.countOrderCommentsBySalePostIds(postIds)
        );
        List<SalePostResponse> content = page.getContent().stream()
                .map(post -> salePostCommentMapper.toPostResponse(
                        post,
                        countMap.getOrDefault(post.getId(), 0L),
                        pendingMap.getOrDefault(post.getId(), 0L),
                        orderMap.getOrDefault(post.getId(), 0L)))
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional(readOnly = true)
    public ChannelStatusSummaryResponse getChannelStatusSummary() {
        List<ChannelConfig> channels = channelConfigRepository.findAll();
        List<String> connectedPages = new ArrayList<>();
        int webhookEnabledCount = 0;
        for (ChannelConfig ch : channels) {
            if (Boolean.TRUE.equals(ch.getWebhookEnabled())) {
                webhookEnabledCount++;
            }
            boolean hasToken = isNonBlank(ch.getAccessToken());
            boolean connected = ch.getPlatform() != PostPlatform.INTERNAL
                    && hasToken
                    && Boolean.TRUE.equals(ch.getWebhookEnabled());
            if (connected) {
                connectedPages.add(ch.getPageName());
            }
        }
        return ChannelStatusSummaryResponse.builder()
                .facebookConnected(!connectedPages.isEmpty() || facebookGraphService.isConfiguredForSending())
                .connectedChannelCount(connectedPages.size())
                .webhookEnabledCount(webhookEnabledCount)
                .connectedPageNames(connectedPages)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SalePostResponse getPostById(String id) {
        SalePost post = salePostRepository.findByIdWithProduct(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.POST_001));
        return salePostCommentMapper.toPostResponse(
                post,
                postCommentRepository.countBySalePostId(id),
                postCommentRepository.countPendingBySalePostId(id, PENDING_WORK_STATUSES),
                postCommentRepository.countOrderCommentsBySalePostId(id)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostCommentResponse> getCommentsByPostId(
            String postId,
            CommentReplyStatus replyStatus,
            CommentIntent intent,
            Pageable pageable) {
        if (!salePostRepository.existsById(postId)) {
            throw new NotFoundException(ErrorCode.POST_001);
        }
        Page<PostComment> page = postCommentRepository.findBySalePostIdFiltered(postId, replyStatus, intent, pageable);
        List<PostCommentResponse> content = page.getContent().stream()
                .map(salePostCommentMapper::toCommentResponse)
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PublicPostCommentResponse> getPublicCommentsByPostId(String postId, Pageable pageable) {
        SalePost post = salePostRepository.findByIdWithProduct(postId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.POST_001));
        if (post.getStatus() != PostStatus.PUBLISHED) {
            throw new NotFoundException(ErrorCode.POST_001);
        }
        Page<PostComment> page = postCommentRepository.findBySalePostIdFiltered(postId, null, null, pageable);
        List<PublicPostCommentResponse> content = page.getContent().stream()
                .map(salePostCommentMapper::toPublicCommentResponse)
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional
    public PostCommentResponse createCustomerComment(String postId, CreatePostCommentRequest request) {
        SalePost post = salePostRepository.findByIdWithProduct(postId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.POST_001));
        if (post.getStatus() != PostStatus.PUBLISHED) {
            throw new BadRequestException(ErrorCode.CMT_004);
        }
        return processIncomingComment(
                post,
                request.getParentCommentId(),
                null,
                PostPlatform.INTERNAL,
                request.getAuthorName(),
                null,
                request.getCommentText(),
                request.isUseLlm(),
                null
        );
    }

    @Override
    @Transactional
    public PostCommentResponse processIncomingComment(
            SalePost post,
            String parentCommentId,
            String externalCommentId,
            PostPlatform platform,
            String authorName,
            String authorExternalId,
            String commentText,
            boolean useLlm,
            LlmOptionsRequest llmOptions) {
        PostComment parentComment = null;
        if (isNonBlank(parentCommentId)) {
            parentComment = postCommentRepository.findWithDetailsById(parentCommentId.trim())
                    .orElseThrow(() -> new NotFoundException(ErrorCode.CMT_001));
            if (!parentComment.getSalePost().getId().equals(post.getId())) {
                throw new BadRequestException(ErrorCode.CMT_002);
            }
        }

        String cleanComment = commentText != null ? commentText.trim() : "";
        String cleanAuthor = isNonBlank(authorName) ? authorName.trim() : "Khách hàng";
        String cleanExternalAuthorId = trimToNull(authorExternalId);
        PostPlatform effectivePlatform = platform != null ? platform : PostPlatform.INTERNAL;

        LlmOptionsRequest effectiveLlm = resolveEffectiveLlmOptions(useLlm, llmOptions);
        ExtractResponse extract = runM3Extraction(cleanComment, effectiveLlm);
        CommentIntent intent = classifyCommentIntent(cleanComment, extract, parentComment);

        Map<String, FieldResultResponse> fieldsForContext = buildFieldsWithPostInheritance(post, intent, extract);
        boolean isOrderOrExchangeNewItem = intent == CommentIntent.ORDER_INTENT
                || (intent == CommentIntent.EXCHANGE_INTENT && isFieldFound(fieldsForContext, "ITEM"));
        DraftOrder mergeCandidate = intent == CommentIntent.ORDER_INTENT
                ? findPendingOrderToMerge(post, parentComment, cleanExternalAuthorId, cleanAuthor)
                : findLatestAuthorOrderForPost(post, parentComment, cleanExternalAuthorId, cleanAuthor);

        VariantAvailabilityCheck variantCheck = isOrderOrExchangeNewItem
                ? evaluateOrderVariantAvailability(
                        post,
                        mergeCandidate != null && mergeCandidate.getStatus() == OrderStatus.PENDING_REVIEW ? mergeCandidate : null,
                        cleanComment,
                        extract,
                        fieldsForContext)
                : VariantAvailabilityCheck.ok();

        DraftOrder draftOrder = null;
        if (intent == CommentIntent.ORDER_INTENT
                && Boolean.TRUE.equals(post.getAutoCreateOrderEnabled())
                && variantCheck.available()) {
            draftOrder = createOrMergeDraftOrder(
                    post,
                    mergeCandidate,
                    cleanAuthor,
                    cleanExternalAuthorId,
                    cleanComment,
                    extract
            );
        } else if (intent == CommentIntent.EXCHANGE_INTENT
                && isFieldFound(fieldsForContext, "ITEM")
                && Boolean.TRUE.equals(post.getAutoCreateOrderEnabled())
                && variantCheck.available()) {
            if (mergeCandidate != null && mergeCandidate.getStatus() == OrderStatus.PENDING_REVIEW) {
                draftOrder = createOrMergeDraftOrder(
                        post,
                        mergeCandidate,
                        cleanAuthor,
                        cleanExternalAuthorId,
                        cleanComment,
                        extract,
                        true,
                        null
                );
            } else {
                draftOrder = createOrMergeDraftOrder(
                        post,
                        null,
                        cleanAuthor,
                        cleanExternalAuthorId,
                        cleanComment,
                        extract,
                        false,
                        mergeCandidate
                );
            }
        } else if ((intent == CommentIntent.RETURN_INTENT
                || intent == CommentIntent.CANCEL_INTENT
                || intent == CommentIntent.EXCHANGE_INTENT)
                && mergeCandidate != null) {
            draftOrder = mergeCandidate;
        }

        PostComment comment = PostComment.builder()
                .salePost(post)
                .parentComment(parentComment)
                .draftOrder(draftOrder)
                .externalCommentId(trimToNull(externalCommentId))
                .platform(effectivePlatform)
                .authorName(cleanAuthor)
                .authorExternalId(cleanExternalAuthorId)
                .commentText(cleanComment)
                .intent(intent)
                .build();

        populateAiReplyAndSummary(comment, post, extract, fieldsForContext, draftOrder, mergeCandidate, effectiveLlm, variantCheck);
        PostComment saved = postCommentRepository.save(comment);
        return salePostCommentMapper.toCommentResponse(saved);
    }

    @Override
    @Transactional
    public PostCommentResponse approveAndSendReply(
            String postId,
            String commentId,
            ApproveCommentReplyRequest request) {
        PostComment comment = loadCommentForPost(postId, commentId);

        String overrideReply = request != null ? trimToNull(request.getReplyText()) : null;
        String finalReply = overrideReply != null ? overrideReply : trimToNull(comment.getAiReplyText());
        if (finalReply == null) {
            throw new BadRequestException(ErrorCode.CMT_003);
        }

        comment.setAiReplyText(finalReply);
        if (comment.getPlatform() == PostPlatform.INTERNAL) {
            comment.setReplyStatus(CommentReplyStatus.REPLIED);
            comment.setRepliedAt(LocalDateTime.now());
        } else {
            try {
                String fbReplyId = facebookGraphService.replyToComment(comment.getExternalCommentId(), finalReply);
                comment.setFbReplyCommentId(trimToNull(fbReplyId));
                comment.setReplyStatus(CommentReplyStatus.REPLIED);
                comment.setRepliedAt(LocalDateTime.now());
            } catch (Exception ex) {
                log.warn("Failed sending reply to Facebook Graph API for comment {}: {}", commentId, ex.getMessage());
                comment.setReplyStatus(CommentReplyStatus.FAILED);
                comment.setAiConfidenceNote(appendNote(
                        comment.getAiConfidenceNote(),
                        "Gửi Graph API thất bại: " + ex.getMessage()
                ));
            }
        }

        PostComment saved = postCommentRepository.save(comment);
        if (saved.getReplyStatus() == CommentReplyStatus.REPLIED) {
            conversationService.syncCommentReplyToConversation(saved, finalReply);
        }
        return salePostCommentMapper.toCommentResponse(saved);
    }

    @Override
    @Transactional
    public PostCommentResponse regenerateReply(
            String postId,
            String commentId,
            RegenerateCommentReplyRequest request) {
        PostComment comment = loadCommentForPost(postId, commentId);
        SalePost post = comment.getSalePost();

        boolean useLlm = request == null || request.isUseLlm();
        LlmOptionsRequest reqOptions = request != null ? request.getLlm() : null;
        LlmOptionsRequest effectiveLlm = resolveEffectiveLlmOptions(useLlm, reqOptions);

        ExtractResponse extract = runM3Extraction(comment.getCommentText(), effectiveLlm);
        CommentIntent intent = classifyCommentIntent(comment.getCommentText(), extract, comment.getParentComment());
        comment.setIntent(intent);

        Map<String, FieldResultResponse> fieldsForContext = buildFieldsWithPostInheritance(post, intent, extract);
        DraftOrder linkedOrder = comment.getDraftOrder();
        DraftOrder mergeCandidate = linkedOrder != null
                ? linkedOrder
                : (intent == CommentIntent.ORDER_INTENT
                ? findPendingOrderToMerge(post, comment.getParentComment(), comment.getAuthorExternalId(), comment.getAuthorName())
                : null);
        VariantAvailabilityCheck variantCheck = intent == CommentIntent.ORDER_INTENT
                ? evaluateOrderVariantAvailability(post, mergeCandidate, comment.getCommentText(), extract, fieldsForContext)
                : VariantAvailabilityCheck.ok();

        if (variantCheck.available() && linkedOrder == null && intent == CommentIntent.ORDER_INTENT
                && Boolean.TRUE.equals(post.getAutoCreateOrderEnabled())) {
            linkedOrder = createOrMergeDraftOrder(
                    post,
                    mergeCandidate,
                    comment.getAuthorName(),
                    comment.getAuthorExternalId(),
                    comment.getCommentText(),
                    extract
            );
            comment.setDraftOrder(linkedOrder);
        } else if (variantCheck.available() && linkedOrder != null && intent == CommentIntent.ORDER_INTENT
                && linkedOrder.getStatus() == OrderStatus.PENDING_REVIEW) {
            linkedOrder = createOrMergeDraftOrder(
                    post,
                    linkedOrder,
                    comment.getAuthorName(),
                    comment.getAuthorExternalId(),
                    comment.getCommentText(),
                    extract
            );
            comment.setDraftOrder(linkedOrder);
        }

        populateAiReplyAndSummary(comment, post, extract, fieldsForContext, linkedOrder, effectiveLlm, variantCheck);
        PostComment saved = postCommentRepository.save(comment);
        return salePostCommentMapper.toCommentResponse(saved);
    }

    @Override
    @Transactional
    public PostCommentResponse createDraftOrderFromComment(String postId, String commentId) {
        PostComment comment = loadCommentForPost(postId, commentId);
        if (comment.getDraftOrder() != null) {
            return salePostCommentMapper.toCommentResponse(comment);
        }
        SalePost post = comment.getSalePost();
        ExtractResponse extract = runM3Extraction(comment.getCommentText(), null);
        Map<String, FieldResultResponse> fieldsForContext =
                buildFieldsWithPostInheritance(post, CommentIntent.ORDER_INTENT, extract);

        DraftOrder mergeCandidate = findPendingOrderToMerge(
                post, comment.getParentComment(), comment.getAuthorExternalId(), comment.getAuthorName());
        VariantAvailabilityCheck variantCheck = evaluateOrderVariantAvailability(
                post, mergeCandidate, comment.getCommentText(), extract, fieldsForContext);
        if (!variantCheck.available()) {
            throw new BadRequestException(variantCheck.buildFullErrorMessage(), ErrorCode.VAR_003);
        }

        DraftOrder order = createOrMergeDraftOrder(
                post,
                mergeCandidate,
                comment.getAuthorName(),
                comment.getAuthorExternalId(),
                comment.getCommentText(),
                extract
        );
        comment.setDraftOrder(order);
        comment.setExtractedSummaryJson(serializeSummary(post, extract, fieldsForContext, order, variantCheck));
        if (comment.getReplyStatus() == CommentReplyStatus.PENDING
                || comment.getReplyStatus() == CommentReplyStatus.SKIPPED) {
            comment.setReplyStatus(CommentReplyStatus.DRAFT_GENERATED);
        }
        if (!isNonBlank(comment.getAiReplyText()) && Boolean.TRUE.equals(post.getAutoReplyEnabled())) {
            populateAiReplyAndSummary(comment, post, extract, fieldsForContext, order, null, variantCheck);
        }
        PostComment saved = postCommentRepository.save(comment);
        return salePostCommentMapper.toCommentResponse(saved);
    }

    @Override
    @Transactional
    public ConversationSessionResponse escalateCommentToInbox(String postId, String commentId) {
        PostComment comment = loadCommentForPost(postId, commentId);
        return conversationService.openOrReuseConversationFromComment(comment.getSalePost(), comment);
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse openOrGetCommentShopInbox(String postId, String commentId) {
        PostComment comment = loadPublishedCommentForPost(postId, commentId);
        return conversationService.openOrGetCommentShopInbox(comment.getSalePost(), comment);
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse sendCommentShopInboxMessage(
            String postId,
            String commentId,
            SendShopInboxMessageRequest request) {
        PostComment comment = loadPublishedCommentForPost(postId, commentId);
        return conversationService.sendCommentShopInboxMessage(comment.getSalePost(), comment, request);
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse openOrGetDirectShopInbox(String postId, OpenShopInboxRequest request) {
        SalePost post = loadPublishedPost(postId);
        return conversationService.openOrGetDirectShopInbox(post, request);
    }

    @Override
    @Transactional(readOnly = true)
    public ShopInboxSessionResponse getDirectShopInbox(String postId, String threadToken) {
        SalePost post = loadPublishedPost(postId);
        return conversationService.getDirectShopInbox(post, threadToken);
    }

    @Override
    @Transactional
    public ShopInboxSessionResponse sendDirectShopInboxMessage(String postId, SendShopInboxMessageRequest request) {
        SalePost post = loadPublishedPost(postId);
        return conversationService.sendDirectShopInboxMessage(post, request);
    }

    private SalePost loadPublishedPost(String postId) {
        SalePost post = salePostRepository.findByIdWithProduct(postId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.POST_001));
        if (post.getStatus() != PostStatus.PUBLISHED) {
            throw new BadRequestException(ErrorCode.CMT_004);
        }
        return post;
    }

    private PostComment loadPublishedCommentForPost(String postId, String commentId) {
        PostComment comment = loadCommentForPost(postId, commentId);
        if (comment.getSalePost().getStatus() != PostStatus.PUBLISHED) {
            throw new BadRequestException(ErrorCode.CMT_004);
        }
        return comment;
    }

    private PostComment loadCommentForPost(String postId, String commentId) {
        PostComment comment = postCommentRepository.findWithDetailsById(commentId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.CMT_001));
        if (comment.getSalePost() == null || !comment.getSalePost().getId().equals(postId)) {
            throw new NotFoundException(ErrorCode.CMT_001);
        }
        return comment;
    }

    private Product resolveOptionalProduct(String sku) {
        String cleanSku = trimToNull(sku);
        if (cleanSku == null) {
            return null;
        }
        return productRepository.findBySkuWithCategory(cleanSku)
                .orElseThrow(() -> new NotFoundException(ErrorCode.PROD_001));
    }

    private Map<String, Long> toCountMap(List<Object[]> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Long> result = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                result.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
            }
        }
        return result;
    }

    private String generateUniquePostCode() {
        for (int attempt = 0; attempt < 25; attempt++) {
            StringBuilder sb = new StringBuilder("POST-");
            for (int i = 0; i < 6; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!salePostRepository.existsByPostCode(candidate)) {
                return candidate;
            }
        }
        return "POST-" + Long.toHexString(System.nanoTime()).toUpperCase(Locale.ROOT);
    }

    private LlmOptionsRequest resolveEffectiveLlmOptions(boolean useLlm, LlmOptionsRequest provided) {
        if (!useLlm) {
            return null;
        }
        if (provided != null && isNonBlank(provided.getProvider())) {
            if ("offline".equalsIgnoreCase(provided.getProvider().trim())) {
                return null;
            }
            return provided;
        }
        LlmStatusResponse status = llmAssistantService.getStatus();
        if (status != null) {
            if (status.isGeminiConfigured()) {
                return LlmOptionsRequest.builder().provider("gemini").build();
            }
            if (status.isOpenaiConfigured()) {
                return LlmOptionsRequest.builder().provider("openai").build();
            }
        }
        return null;
    }

    private ExtractResponse runM3Extraction(String commentText, LlmOptionsRequest llmOptions) {
        return extractionService.extractSingle(ExtractRequest.builder()
                .text(commentText)
                .method(ExtractionMethod.M3_hybrid_ner_norm)
                .useLlm(llmOptions != null)
                .llm(llmOptions)
                .build());
    }

    private CommentIntent classifyCommentIntent(
            String rawComment,
            ExtractResponse extract,
            PostComment parentComment) {
        String asciiRaw = TextUtils.normalizeLookup(rawComment);
        String asciiNorm = extract.getLlmPreprocess() != null && isNonBlank(extract.getLlmPreprocess().getNormalizedText())
                ? TextUtils.normalizeLookup(extract.getLlmPreprocess().getNormalizedText())
                : asciiRaw;

        Map<String, FieldResultResponse> fields = extract.getFields() != null
                ? extract.getFields()
                : Collections.emptyMap();

        if (Boolean.TRUE.equals(extract.getReturnIntentDetected())) {
            return CommentIntent.RETURN_INTENT;
        }
        if (Boolean.TRUE.equals(extract.getCancelIntentDetected())) {
            return CommentIntent.CANCEL_INTENT;
        }
        if (Boolean.TRUE.equals(extract.getExchangeIntentDetected())) {
            return CommentIntent.EXCHANGE_INTENT;
        }

        boolean hasShirtInCatalog = isFieldFound(fields, "ITEM")
                || containsAnyPhrase(asciiRaw, SHIRT_CUES)
                || containsAnyPhrase(asciiNorm, SHIRT_CUES);

        boolean itemOutOfCatalog = fields.get("ITEM") != null
                && fields.get("ITEM").getStatus() == FieldStatus.OUT_OF_CATALOG;
        boolean hasNonShirtKeyword = hasNonShirtKeywordInComment(rawComment, asciiRaw, asciiNorm, fields);

        // BR-9.1 priority 1: Non-shirt products without any shirt catalog reference -> OUT_OF_CATALOG
        if ((itemOutOfCatalog || hasNonShirtKeyword) && !hasShirtInCatalog) {
            return CommentIntent.OUT_OF_CATALOG;
        }

        // BR-9.1 priority 2: Valid phone OR >= 2 order signals (including action verbs & product attributes)
        boolean hasValidPhone = hasValidVnPhone(rawComment, fields);
        boolean hasInquiryCue = isProductInquiryText(asciiRaw) || isProductInquiryText(asciiNorm);
        boolean hasActionVerb = containsOrderActionVerb(asciiRaw) || containsOrderActionVerb(asciiNorm);

        int attrSignals = 0;
        if (isFieldFound(fields, "ITEM")) attrSignals++;
        if (isFieldKnownOrAmbiguous(fields, "ATTR_COLOR")
                || variantResolver.detectExplicitUnlistedColor(rawComment) != null) attrSignals++;
        if (isFieldKnownOrAmbiguous(fields, "ATTR_SIZE")
                || variantResolver.detectExplicitUnlistedSize(rawComment) != null) attrSignals++;
        if (isFieldFound(fields, "QTY")) attrSignals++;
        if (isFieldFound(fields, "ADDR")) attrSignals++;

        int totalOrderSignals = attrSignals + (hasActionVerb ? 1 : 0);

        if (hasValidPhone) {
            return CommentIntent.ORDER_INTENT;
        }
        if (hasActionVerb && totalOrderSignals >= 2) {
            return CommentIntent.ORDER_INTENT;
        }
        if (!hasInquiryCue && attrSignals >= 2) {
            return CommentIntent.ORDER_INTENT;
        }

        boolean replyToUnresolvedOrder = parentComment != null
                && parentComment.getDraftOrder() != null
                && parentComment.getDraftOrder().getStatus() == OrderStatus.PENDING_REVIEW;
        if (replyToUnresolvedOrder && !hasInquiryCue && (totalOrderSignals >= 1 || isFieldFound(fields, "NAME"))) {
            return CommentIntent.ORDER_INTENT;
        }

        // BR-9.1 priority 3: Product inquiry keywords
        if (hasInquiryCue) {
            return CommentIntent.PRODUCT_INQUIRY;
        }

        return CommentIntent.GENERAL_CHAT;
    }

    private boolean isProductInquiryText(String ascii) {
        if (!isNonBlank(ascii)) {
            return false;
        }
        return containsAnyPhrase(ascii, PRODUCT_INQUIRY_CUES)
                || containsAnyPhrase(ascii, SHIPPING_INQUIRY_CUES);
    }

    private boolean containsOrderActionVerb(String ascii) {
        if (!isNonBlank(ascii)) {
            return false;
        }
        String scrubbed = ascii;
        for (String skipPhrase : INQUIRY_SKIP_CHO_CUES) {
            scrubbed = scrubbed.replace(skipPhrase, " ");
        }
        for (String shipInquiry : SHIPPING_INQUIRY_CUES) {
            scrubbed = scrubbed.replace(shipInquiry, " ");
        }
        if (containsAnyPhrase(scrubbed, ORDER_ACTION_CUES)) {
            return true;
        }
        return containsWord(scrubbed, "ship");
    }

    private boolean hasValidVnPhone(String rawText, Map<String, FieldResultResponse> fields) {
        FieldResultResponse phoneField = fields.get("PHONE");
        if (phoneField != null && phoneField.getStatus() == FieldStatus.FOUND
                && TextUtils.isValidVnPhone(phoneField.getValue())) {
            return true;
        }
        if (!isNonBlank(rawText)) {
            return false;
        }
        Matcher matcher = PHONE_CANDIDATE_PATTERN.matcher(rawText);
        while (matcher.find()) {
            if (TextUtils.isValidVnPhone(matcher.group())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasNonShirtKeywordInComment(
            String rawComment,
            String asciiRaw,
            String asciiNorm,
            Map<String, FieldResultResponse> fields) {
        String scrubbedRaw = scrubNonProductContext(asciiRaw, rawComment, fields);
        String scrubbedNorm = scrubNonProductContext(asciiNorm, rawComment, fields);
        return containsAnyPhrase(scrubbedRaw, NON_SHIRT_CUES)
                || containsAnyPhrase(scrubbedNorm, NON_SHIRT_CUES)
                || NON_SHIRT_QUAN_PATTERN.matcher(scrubbedRaw).find()
                || NON_SHIRT_QUAN_PATTERN.matcher(scrubbedNorm).find();
    }

    private String scrubNonProductContext(
            String asciiText,
            String rawComment,
            Map<String, FieldResultResponse> fields) {
        if (!isNonBlank(asciiText)) {
            return "";
        }
        String scrubbed = asciiText.replaceAll("\\bcau\\s+giay\\b", " ");
        FieldResultResponse addrField = fields.get("ADDR");
        if (addrField != null && isNonBlank(addrField.getValue())) {
            String asciiAddr = TextUtils.normalizeLookup(addrField.getValue());
            if (isNonBlank(asciiAddr) && scrubbed.contains(asciiAddr)) {
                scrubbed = scrubbed.replace(asciiAddr, " ");
            }
        }
        String rawLower = rawComment != null ? rawComment.toLowerCase(Locale.ROOT) : "";
        if (rawLower.contains("giấy") && !rawLower.contains("giày")) {
            scrubbed = scrubbed.replaceAll("\\bgiay\\b", " ");
        }
        if (rawLower.contains("đẹp") && !rawLower.contains("dép")) {
            scrubbed = scrubbed.replaceAll("\\bdep\\b", " ");
        }
        if ((rawLower.contains("đảm") || rawLower.contains("đậm") || rawLower.contains("đấm"))
                && !rawLower.contains("đầm")) {
            scrubbed = scrubbed.replaceAll("\\bdam\\b", " ");
        }
        return scrubbed;
    }

    private boolean containsAnyPhrase(String ascii, List<String> phrases) {
        if (!isNonBlank(ascii)) {
            return false;
        }
        for (String phrase : phrases) {
            if (containsWord(ascii, phrase)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsWord(String ascii, String phrase) {
        String escaped = Pattern.quote(phrase).replace(" ", "\\E\\s+\\Q");
        return Pattern.compile("(?<!\\p{Alnum})" + escaped + "(?!\\p{Alnum})").matcher(ascii).find();
    }

    private Map<String, FieldResultResponse> buildFieldsWithPostInheritance(
            SalePost post,
            CommentIntent intent,
            ExtractResponse extract) {
        Map<String, FieldResultResponse> merged = new LinkedHashMap<>();
        if (extract.getFields() != null) {
            merged.putAll(extract.getFields());
        }
        if (intent == CommentIntent.ORDER_INTENT && post.getProduct() != null && !isFieldFound(merged, "ITEM")) {
            Product product = post.getProduct();
            merged.put("ITEM", FieldResultResponse.builder()
                    .value(product.getName())
                    .normalizedValue(product.getSku())
                    .status(FieldStatus.FOUND)
                    .build());
        }
        return merged;
    }

    private VariantAvailabilityCheck evaluateOrderVariantAvailability(
            SalePost post,
            DraftOrder mergeTarget,
            String rawComment,
            ExtractResponse extract,
            Map<String, FieldResultResponse> fields) {
        List<DraftOrderItemRequest> incomingItems = buildExtractedOrderItems(post, extract, fields);

        String fallbackUnlistedColor = variantResolver.detectExplicitUnlistedColor(rawComment);
        String fallbackUnlistedSize = variantResolver.detectExplicitUnlistedSize(rawComment);

        for (DraftOrderItemRequest item : incomingItems) {
            Product product = resolveProductForCandidate(post, item.getSku());
            if (product == null) {
                continue;
            }
            String colorToCheck = firstNonBlank(item.getColor(), fallbackUnlistedColor);
            String sizeToCheck = firstNonBlank(item.getSize(), fallbackUnlistedSize);
            CatalogVariantResolver.ResolvedVariantCheck check =
                    variantResolver.validateSelection(product, colorToCheck, sizeToCheck);
            if (!check.available()) {
                return new VariantAvailabilityCheck(false, check.unavailableReason(), check.availableVariantLabels());
            }
        }

        if (mergeTarget != null) {
            List<DraftOrderItemRequest> mergedItems = mergeOrderItems(mergeTarget.getItems(), incomingItems);
            for (DraftOrderItemRequest mergedItem : mergedItems) {
                Product product = resolveProductForCandidate(post, mergedItem.getSku());
                if (product == null) {
                    continue;
                }
                CatalogVariantResolver.ResolvedVariantCheck check =
                        variantResolver.validateSelection(product, mergedItem.getColor(), mergedItem.getSize());
                if (!check.available()) {
                    return new VariantAvailabilityCheck(false, check.unavailableReason(), check.availableVariantLabels());
                }
            }
        }

        return VariantAvailabilityCheck.ok();
    }

    private Product resolveProductForCandidate(SalePost post, String sku) {
        String cleanSku = trimToNull(sku);
        if (cleanSku != null) {
            if (post.getProduct() != null && cleanSku.equalsIgnoreCase(post.getProduct().getSku())) {
                return post.getProduct();
            }
            return productRepository.findBySkuWithCategory(cleanSku).orElse(post.getProduct());
        }
        return post.getProduct();
    }

    private DraftOrder createOrMergeDraftOrder(
            SalePost post,
            DraftOrder existingOrder,
            String authorName,
            String authorExternalId,
            String rawComment,
            ExtractResponse extract) {
        return createOrMergeDraftOrder(post, existingOrder, authorName, authorExternalId, rawComment, extract, false, null);
    }

    private DraftOrder createOrMergeDraftOrder(
            SalePost post,
            DraftOrder existingOrder,
            String authorName,
            String authorExternalId,
            String rawComment,
            ExtractResponse extract,
            boolean replaceItemsOnMerge,
            DraftOrder exchangeOriginOrder) {

        Map<String, FieldResultResponse> fields = extract.getFields() != null
                ? extract.getFields()
                : Collections.emptyMap();
        String newPhone = fieldValueIfFound(fields, "PHONE");
        if (newPhone == null) {
            newPhone = extractPhoneFallback(rawComment);
        }
        String newAddress = fieldValueIfFound(fields, "ADDR");
        String newDeliveryTime = fieldValueIfFound(fields, "TIME");
        String newCustomerName = isNonBlank(fieldValueIfFound(fields, "NAME"))
                ? fieldValueIfFound(fields, "NAME")
                : authorName;

        List<DraftOrderItemRequest> newItems = buildExtractedOrderItems(post, extract, fields);

        if (existingOrder == null) {
            String inheritedCustomer = firstNonBlank(
                    newCustomerName,
                    exchangeOriginOrder != null ? exchangeOriginOrder.getCustomerName() : null);
            String inheritedPhone = firstNonBlank(
                    newPhone,
                    exchangeOriginOrder != null ? exchangeOriginOrder.getPhone() : null);
            String inheritedAddr = firstNonBlank(
                    newAddress,
                    exchangeOriginOrder != null ? exchangeOriginOrder.getShippingAddress() : null);
            String orderNote = exchangeOriginOrder != null
                    ? "Đổi mẫu từ đơn #" + exchangeOriginOrder.getOrderCode() + " (Bài đăng " + post.getPostCode() + ")"
                    : "Nguồn: Bài đăng " + post.getPostCode();

            CreateDraftOrderRequest createRequest = CreateDraftOrderRequest.builder()
                    .rawMessage(truncate(rawComment, MAX_RAW_MESSAGE_LEN))
                    .customerName(inheritedCustomer)
                    .phone(inheritedPhone)
                    .shippingAddress(inheritedAddr)
                    .deliveryTime(newDeliveryTime)
                    .orderNote(orderNote)
                    .orderType(exchangeOriginOrder != null ? "EXCHANGE" : "STANDARD")
                    .exchangeFromOrderId(exchangeOriginOrder != null ? exchangeOriginOrder.getId() : null)
                    .extractionEngine(ExtractionMethod.M3_hybrid_ner_norm.name())
                    .items(newItems)
                    .evidenceSpans(buildSafeEvidenceSpans(rawComment, 0, extract))
                    .build();
            return draftOrderService.syncCommentDraftOrder(null, createRequest);
        }

        // BR-9.4: Merge follow-up comment fields into the unresolved draft order
        String existingRaw = existingOrder.getRawMessage() != null ? existingOrder.getRawMessage() : "";
        boolean alreadyContains = existingRaw.contains(rawComment);
        int newTextOffset = existingRaw.length();
        String combinedRaw;
        if (alreadyContains || rawComment.isBlank()) {
            combinedRaw = truncate(existingRaw, MAX_RAW_MESSAGE_LEN);
        } else if (existingRaw.isBlank()) {
            combinedRaw = truncate(rawComment, MAX_RAW_MESSAGE_LEN);
            newTextOffset = 0;
        } else {
            newTextOffset = existingRaw.length() + 3;
            combinedRaw = truncate(existingRaw + " | " + rawComment, MAX_RAW_MESSAGE_LEN);
        }

        String mergedPhone = TextUtils.isValidVnPhone(newPhone) && !TextUtils.isValidVnPhone(existingOrder.getPhone())
                ? newPhone
                : firstNonBlank(existingOrder.getPhone(), newPhone);
        String mergedAddress = preferMoreCompleteText(existingOrder.getShippingAddress(), newAddress, 8);
        String mergedTime = firstNonBlank(existingOrder.getDeliveryTime(), newDeliveryTime);
        String mergedCustomer = firstNonBlank(existingOrder.getCustomerName(), newCustomerName);

        List<DraftOrderItemRequest> mergedItems = replaceItemsOnMerge
                ? newItems
                : mergeOrderItems(existingOrder.getItems(), newItems);
        List<EvidenceSpanRequest> mergedSpans = new ArrayList<>();
        if (existingOrder.getEvidenceSpans() != null) {
            for (OrderEvidenceSpan oldSpan : existingOrder.getEvidenceSpans()) {
                if (isSpanBoundsValid(oldSpan.getStartOffset(), oldSpan.getEndOffset(), combinedRaw.length())) {
                    mergedSpans.add(EvidenceSpanRequest.builder()
                            .label(oldSpan.getLabel())
                            .startOffset(oldSpan.getStartOffset())
                            .endOffset(oldSpan.getEndOffset())
                            .spanText(oldSpan.getSpanText())
                            .confidence(oldSpan.getConfidence())
                            .build());
                }
            }
        }
        if (!alreadyContains) {
            mergedSpans.addAll(buildSafeEvidenceSpans(combinedRaw, newTextOffset, extract));
        }

        CreateDraftOrderRequest mergeRequest = CreateDraftOrderRequest.builder()
                .rawMessage(combinedRaw)
                .customerName(mergedCustomer)
                .phone(mergedPhone)
                .shippingAddress(mergedAddress)
                .deliveryTime(mergedTime)
                .priceNote(existingOrder.getPriceNote())
                .orderNote(existingOrder.getOrderNote())
                .extractionEngine(ExtractionMethod.M3_hybrid_ner_norm.name())
                .items(mergedItems)
                .evidenceSpans(mergedSpans)
                .build();
        return draftOrderService.syncCommentDraftOrder(existingOrder.getId(), mergeRequest);
    }

    private DraftOrder findPendingOrderToMerge(
            SalePost post,
            PostComment parentComment,
            String authorExternalId,
            String authorName) {
        PostComment cursor = parentComment;
        while (cursor != null) {
            DraftOrder parentOrder = cursor.getDraftOrder();
            if (isMergeableDraftOrder(parentOrder)) {
                return parentOrder;
            }
            cursor = cursor.getParentComment();
        }

        if (isNonBlank(authorExternalId)) {
            List<PostComment> matches = postCommentRepository.findUnresolvedOrderCommentsByExternalAuthor(
                    post.getId(), authorExternalId.trim(), OrderStatus.PENDING_REVIEW);
            for (PostComment match : matches) {
                if (isMergeableDraftOrder(match.getDraftOrder())) {
                    return match.getDraftOrder();
                }
            }
        }

        if (isNonBlank(authorName)) {
            List<PostComment> matches = postCommentRepository.findUnresolvedOrderCommentsByAuthorName(
                    post.getId(), authorName.trim(), OrderStatus.PENDING_REVIEW);
            for (PostComment match : matches) {
                if (isMergeableDraftOrder(match.getDraftOrder())) {
                    return match.getDraftOrder();
                }
            }
        }
        return null;
    }

    private DraftOrder findLatestAuthorOrderForPost(
            SalePost post,
            PostComment parentComment,
            String authorExternalId,
            String authorName) {
        PostComment cursor = parentComment;
        while (cursor != null) {
            if (cursor.getDraftOrder() != null) {
                return cursor.getDraftOrder();
            }
            cursor = cursor.getParentComment();
        }
        if (isNonBlank(authorExternalId)) {
            List<PostComment> matches = postCommentRepository.findRecentOrderCommentsByExternalAuthor(
                    post.getId(), authorExternalId.trim());
            if (!matches.isEmpty() && matches.get(0).getDraftOrder() != null) {
                return matches.get(0).getDraftOrder();
            }
        }
        if (isNonBlank(authorName)) {
            List<PostComment> matches = postCommentRepository.findRecentOrderCommentsByAuthorName(
                    post.getId(), authorName.trim());
            if (!matches.isEmpty() && matches.get(0).getDraftOrder() != null) {
                return matches.get(0).getDraftOrder();
            }
        }
        return null;
    }

    private boolean isMergeableDraftOrder(DraftOrder order) {
        return order != null
                && order.getStatus() == OrderStatus.PENDING_REVIEW
                && Boolean.TRUE.equals(order.getNeedsManualReview());
    }

    private List<DraftOrderItemRequest> buildExtractedOrderItems(
            SalePost post,
            ExtractResponse extract,
            Map<String, FieldResultResponse> fields) {
        Product postProduct = post.getProduct();
        List<DraftOrderItemRequest> items = new ArrayList<>();

        if (extract.getLineItems() != null && !extract.getLineItems().isEmpty()) {
            for (LineOrderItemResponse line : extract.getLineItems()) {
                String sku = trimToNull(line.getSku());
                String categoryCode = trimToNull(line.getCategoryCode());
                FieldStatus skuStatus = line.getItemStatus() != null ? line.getItemStatus() : FieldStatus.MISSING;
                String rawProdText = firstNonBlank(line.getRawProductText(), line.getItem());

                if (sku == null && postProduct != null) {
                    sku = postProduct.getSku();
                    categoryCode = postProduct.getCategory() != null ? postProduct.getCategory().getCategoryCode() : null;
                    skuStatus = FieldStatus.FOUND;
                    if (!isNonBlank(rawProdText)) {
                        rawProdText = postProduct.getName();
                    }
                }
                if (!isNonBlank(rawProdText)) {
                    rawProdText = postProduct != null ? postProduct.getName() : post.getTitle();
                }

                String color = firstNonBlank(line.getAttrColor(), line.getColorCode());
                String size = firstNonBlank(line.getAttrSize(), line.getSizeCode());
                Integer unitPrice = resolveFallbackUnitPrice(post, line.getSku(), color, size, line.getUnitPriceVnd());

                items.add(DraftOrderItemRequest.builder()
                        .sku(sku)
                        .variantId(trimToNull(line.getVariantId()))
                        .categoryCode(categoryCode)
                        .rawProductText(truncate(rawProdText, 255))
                        .quantity(line.getQty())
                        .color(color)
                        .size(size)
                        .unitPriceVnd(unitPrice)
                        .skuStatus(skuStatus)
                        .build());
            }
        }

        if (items.isEmpty()) {
            FieldResultResponse itemField = fields.get("ITEM");
            FieldResultResponse colorField = fields.get("ATTR_COLOR");
            FieldResultResponse sizeField = fields.get("ATTR_SIZE");
            FieldResultResponse qtyField = fields.get("QTY");

            String sku = itemField != null && itemField.getStatus() == FieldStatus.FOUND
                    && itemField.getNormalizedValue() != null
                    ? String.valueOf(itemField.getNormalizedValue())
                    : null;
            FieldStatus skuStatus = sku != null ? FieldStatus.FOUND : FieldStatus.MISSING;
            String categoryCode = null;
            String rawProductText = itemField != null ? trimToNull(itemField.getValue()) : null;

            if (sku == null && postProduct != null) {
                sku = postProduct.getSku();
                categoryCode = postProduct.getCategory() != null ? postProduct.getCategory().getCategoryCode() : null;
                skuStatus = FieldStatus.FOUND;
                if (rawProductText == null) {
                    rawProductText = postProduct.getName();
                }
            }
            if (rawProductText == null) {
                rawProductText = post.getTitle();
            }

            String color = colorField != null ? trimToNull(colorField.getValue()) : null;
            String size = sizeField != null ? trimToNull(sizeField.getValue()) : null;
            Integer qty = parseIntegerValue(qtyField);
            Integer unitPrice = resolveFallbackUnitPrice(post, sku, color, size, null);

            items.add(DraftOrderItemRequest.builder()
                    .sku(sku)
                    .categoryCode(categoryCode)
                    .rawProductText(truncate(rawProductText, 255))
                    .quantity(qty)
                    .color(color)
                    .size(size)
                    .unitPriceVnd(unitPrice)
                    .skuStatus(skuStatus)
                    .build());
        }

        return items;
    }

    private Integer resolveFallbackUnitPrice(
            SalePost post,
            String extractedSku,
            String color,
            String size,
            Integer extractedPrice) {
        if (extractedPrice != null && extractedPrice > 0) {
            return extractedPrice;
        }
        Product postProduct = post.getProduct();
        if (postProduct != null && (extractedSku == null || extractedSku.equalsIgnoreCase(postProduct.getSku()))
                && isNonBlank(color) && isNonBlank(size)) {
            Optional<ProductVariant> variant = variantResolver.findVariant(postProduct, color, size);
            if (variant.isPresent() && Boolean.TRUE.equals(variant.get().getActive())
                    && variant.get().getPriceVnd() != null) {
                return variant.get().getPriceVnd();
            }
        }
        return post.getPriceVnd();
    }

    private List<DraftOrderItemRequest> mergeOrderItems(
            List<DraftOrderItem> existingItems,
            List<DraftOrderItemRequest> incomingItems) {
        List<DraftOrderItemRequest> merged = new ArrayList<>();
        if (existingItems != null) {
            for (DraftOrderItem oldItem : existingItems) {
                merged.add(DraftOrderItemRequest.builder()
                        .sku(oldItem.getSku())
                        .variantId(oldItem.getVariantId())
                        .categoryCode(oldItem.getCategoryCode())
                        .rawProductText(oldItem.getRawProductText())
                        .quantity(oldItem.getQuantity())
                        .color(oldItem.getColor())
                        .size(oldItem.getSize())
                        .unitPriceVnd(oldItem.getUnitPriceVnd())
                        .skuStatus(oldItem.getSkuStatus())
                        .build());
            }
        }

        for (DraftOrderItemRequest inc : incomingItems) {
            if (merged.isEmpty()) {
                merged.add(inc);
                continue;
            }
            DraftOrderItemRequest target = merged.get(0);
            boolean mergedIntoFirst = false;
            boolean sameProductOrGeneric = target.getSku() == null
                    || inc.getSku() == null
                    || target.getSku().equalsIgnoreCase(inc.getSku());

            if (sameProductOrGeneric) {
                if (target.getSkuStatus() != FieldStatus.FOUND && isNonBlank(inc.getSku())) {
                    target.setSku(inc.getSku());
                    target.setCategoryCode(firstNonBlank(inc.getCategoryCode(), target.getCategoryCode()));
                    target.setRawProductText(inc.getRawProductText());
                    target.setSkuStatus(FieldStatus.FOUND);
                    mergedIntoFirst = true;
                }
                if (!isNonBlank(target.getColor()) && isNonBlank(inc.getColor())) {
                    target.setColor(inc.getColor());
                    mergedIntoFirst = true;
                }
                if (!isNonBlank(target.getSize()) && isNonBlank(inc.getSize())) {
                    target.setSize(inc.getSize());
                    mergedIntoFirst = true;
                }
                if ((target.getQuantity() == null || target.getQuantity() <= 0)
                        && inc.getQuantity() != null && inc.getQuantity() > 0) {
                    target.setQuantity(inc.getQuantity());
                    mergedIntoFirst = true;
                }
                if (target.getUnitPriceVnd() == null && inc.getUnitPriceVnd() != null) {
                    target.setUnitPriceVnd(inc.getUnitPriceVnd());
                }
                // Follow-up comment only added phone/address without changing product -> do not duplicate row
                boolean incomingHasNoDistinctVariation = !isNonBlank(inc.getColor())
                        && !isNonBlank(inc.getSize())
                        && (inc.getQuantity() == null || inc.getQuantity() <= 0);
                if (mergedIntoFirst || incomingHasNoDistinctVariation
                        || (Objects.equals(target.getColor(), inc.getColor())
                        && Objects.equals(target.getSize(), inc.getSize()))) {
                    continue;
                }
            }
            merged.add(inc);
        }
        return merged;
    }

    private void populateAiReplyAndSummary(
            PostComment comment,
            SalePost post,
            ExtractResponse extract,
            Map<String, FieldResultResponse> fieldsForContext,
            DraftOrder draftOrder,
            LlmOptionsRequest effectiveLlm,
            VariantAvailabilityCheck variantCheck) {
        populateAiReplyAndSummary(comment, post, extract, fieldsForContext, draftOrder, null, effectiveLlm, variantCheck);
    }

    private void populateAiReplyAndSummary(
            PostComment comment,
            SalePost post,
            ExtractResponse extract,
            Map<String, FieldResultResponse> fieldsForContext,
            DraftOrder draftOrder,
            DraftOrder existingReferenceOrder,
            LlmOptionsRequest effectiveLlm,
            VariantAvailabilityCheck variantCheck) {
        Product product = post.getProduct();
        List<String> availableColors = resolveAvailableColors(product);
        List<String> availableSizes = resolveAvailableSizes(product);
        List<String> missingOrAmbiguous = collectMissingOrAmbiguousFields(fieldsForContext, draftOrder);

        comment.setExtractedSummaryJson(serializeSummary(post, extract, fieldsForContext, draftOrder, variantCheck));

        if (!Boolean.TRUE.equals(post.getAutoReplyEnabled())) {
            comment.setReplyStatus(CommentReplyStatus.SKIPPED);
            comment.setAiReplyText(null);
            comment.setAiProviderUsed(null);
            comment.setAiConfidenceNote("Bài đăng đang tắt tự động trả lời (auto_reply_enabled = false).");
            return;
        }

        String normalizedCommentText = extract.getLlmPreprocess() != null
                && isNonBlank(extract.getLlmPreprocess().getNormalizedText())
                ? extract.getLlmPreprocess().getNormalizedText()
                : comment.getCommentText();

        String unavailableReason = variantCheck != null && !variantCheck.available()
                ? variantCheck.reason()
                : null;
        List<String> availableVariants = variantCheck != null && !variantCheck.available()
                ? variantCheck.availableVariantLabels()
                : List.of();

        DraftOrder refOrder = existingReferenceOrder != null ? existingReferenceOrder : draftOrder;
        List<String> altProducts = comment.getIntent() == CommentIntent.EXCHANGE_INTENT
                && !isFieldFound(fieldsForContext, "ITEM")
                ? resolveAlternativeProductSuggestions(product)
                : List.of();

        LlmAssistantService.CommentReplyContext context = new LlmAssistantService.CommentReplyContext(
                post.getTitle(),
                post.getContent(),
                post.getPriceVnd(),
                product != null ? product.getSku() : null,
                product != null ? product.getName() : null,
                comment.getAuthorName(),
                comment.getCommentText(),
                normalizedCommentText,
                comment.getIntent(),
                fieldsForContext,
                missingOrAmbiguous,
                draftOrder != null ? draftOrder.getOrderCode() : null,
                availableColors,
                availableSizes,
                unavailableReason,
                availableVariants,
                refOrder != null ? refOrder.getOrderCode() : null,
                refOrder != null && refOrder.getStatus() != null ? refOrder.getStatus().name() : null,
                summarizeOrderForContext(refOrder),
                altProducts
        );

        LlmAssistantService.CommentReplyGenerationResult replyResult =
                llmAssistantService.generatePostCommentReply(context, effectiveLlm);

        comment.setAiReplyText(truncate(replyResult.replyText(), 2000));
        comment.setAiProviderUsed(trimToNull(replyResult.providerUsed()));
        comment.setAiConfidenceNote(buildConfidenceNote(replyResult.fallbackReason(), draftOrder, missingOrAmbiguous, variantCheck));

        if ((comment.getIntent() == CommentIntent.ORDER_INTENT || comment.getIntent() == CommentIntent.EXCHANGE_INTENT)
                && draftOrder != null
                && draftOrder.getStatus() == OrderStatus.PENDING_REVIEW) {
            comment.setReplyStatus(CommentReplyStatus.DRAFT_GENERATED);
        } else {
            comment.setReplyStatus(CommentReplyStatus.PENDING);
        }
    }

    private List<String> resolveAlternativeProductSuggestions(Product excludeProduct) {
        String excludeSku = excludeProduct != null ? excludeProduct.getSku() : null;
        List<String> out = new ArrayList<>();
        for (Product p : productRepository.findAllActiveWithCategory()) {
            if (excludeSku != null && excludeSku.equalsIgnoreCase(p.getSku())) {
                continue;
            }
            int minPrice = productVariantRepository.findByProduct_IdOrderByVariantSkuAsc(p.getId()).stream()
                    .filter(v -> Boolean.TRUE.equals(v.getActive()) && v.getStockQuantity() != null && v.getStockQuantity() > 0)
                    .mapToInt(ProductVariant::getPriceVnd)
                    .min()
                    .orElse(0);
            if (minPrice > 0) {
                out.add(p.getName() + " (" + p.getSku() + ", từ " + String.format("%,d", minPrice).replace(',', '.') + "đ)");
                if (out.size() >= 3) {
                    break;
                }
            }
        }
        return out;
    }

    private String summarizeOrderForContext(DraftOrder order) {
        if (order == null || order.getItems() == null || order.getItems().isEmpty()) {
            return null;
        }
        return order.getItems().stream()
                .map(it -> (it.getQuantity() != null ? it.getQuantity() + "x " : "")
                        + firstNonBlank(it.getRawProductText(), it.getSku(), "Sản phẩm")
                        + (isNonBlank(it.getColor()) || isNonBlank(it.getSize())
                        ? " (" + firstNonBlank(it.getColor(), "?") + "/" + firstNonBlank(it.getSize(), "?") + ")"
                        : ""))
                .collect(Collectors.joining(", "));
    }

    private List<String> resolveAvailableColors(Product product) {
        Set<String> colors = new LinkedHashSet<>();
        if (product != null) {
            for (ProductVariant v : productVariantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId())) {
                if (Boolean.TRUE.equals(v.getActive()) && (v.getStockQuantity() == null || v.getStockQuantity() > 0)) {
                    colors.add(v.getColorCode());
                }
            }
            return colors.stream().limit(8).toList();
        }
        for (CatalogColor c : catalogColorRepository.findAllByOrderByCodeAsc()) {
            if (!Boolean.TRUE.equals(c.getAmbiguous())) {
                colors.add(c.getName());
            }
        }
        return colors.stream().limit(8).toList();
    }

    private List<String> resolveAvailableSizes(Product product) {
        Set<String> sizes = new LinkedHashSet<>();
        if (product != null) {
            for (ProductVariant v : productVariantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId())) {
                if (Boolean.TRUE.equals(v.getActive()) && (v.getStockQuantity() == null || v.getStockQuantity() > 0)) {
                    sizes.add(v.getSizeCode());
                }
            }
            return sizes.stream().limit(8).toList();
        }
        for (CatalogSize s : catalogSizeRepository.findAllByOrderByCodeAsc()) {
            if (!Boolean.TRUE.equals(s.getAmbiguous())) {
                sizes.add(s.getCode());
            }
        }
        return sizes.stream().limit(8).toList();
    }

    private List<String> collectMissingOrAmbiguousFields(
            Map<String, FieldResultResponse> fields,
            DraftOrder draftOrder) {
        List<String> missing = new ArrayList<>();
        if (draftOrder != null) {
            if (!TextUtils.isValidVnPhone(draftOrder.getPhone())) {
                missing.add("số điện thoại");
            }
            if (!isNonBlank(draftOrder.getShippingAddress()) || draftOrder.getShippingAddress().trim().length() < 8) {
                missing.add("địa chỉ nhận hàng");
            }
            DraftOrderItem firstItem = draftOrder.getItems() != null && !draftOrder.getItems().isEmpty()
                    ? draftOrder.getItems().get(0)
                    : null;
            if (firstItem == null || !isNonBlank(firstItem.getColor())) {
                missing.add("màu áo cụ thể");
            }
            if (firstItem == null || !isNonBlank(firstItem.getSize())) {
                missing.add("size áo");
            }
            if (firstItem == null || firstItem.getQuantity() == null || firstItem.getQuantity() <= 0) {
                missing.add("số lượng");
            }
            return missing;
        }

        if (!isFieldFound(fields, "ATTR_COLOR")) {
            missing.add("màu áo cụ thể");
        }
        if (!isFieldFound(fields, "ATTR_SIZE")) {
            missing.add("size áo");
        }
        if (!isFieldFound(fields, "QTY")) {
            missing.add("số lượng");
        }
        if (!isFieldFound(fields, "PHONE")) {
            missing.add("số điện thoại");
        }
        if (!isFieldFound(fields, "ADDR")) {
            missing.add("địa chỉ nhận hàng");
        }
        return missing;
    }

    private String serializeSummary(
            SalePost post,
            ExtractResponse extract,
            Map<String, FieldResultResponse> fields,
            DraftOrder draftOrder,
            VariantAvailabilityCheck variantCheck) {
        Map<String, Object> summary = new LinkedHashMap<>();
        boolean inheritedFromPost = post.getProduct() != null
                && !isFieldFound(extract.getFields() != null ? extract.getFields() : Map.of(), "ITEM")
                && isFieldFound(fields, "ITEM");

        FieldResultResponse item = fields.get("ITEM");
        summary.put("item", item != null ? item.getValue() : null);
        summary.put("sku", item != null ? item.getNormalizedValue() : (post.getProduct() != null ? post.getProduct().getSku() : null));
        String rawExtractText = extract.getLlmPreprocess() != null ? extract.getLlmPreprocess().getOriginalText() : null;
        String normExtractText = extract.getLlmPreprocess() != null ? extract.getLlmPreprocess().getNormalizedText() : null;
        summary.put("color", trimToNull(firstNonBlank(
                fieldValueIfPresent(fields, "ATTR_COLOR"),
                variantResolver.detectExplicitUnlistedColor(rawExtractText),
                variantResolver.detectExplicitUnlistedColor(normExtractText)
        )));
        summary.put("size", trimToNull(firstNonBlank(
                fieldValueIfPresent(fields, "ATTR_SIZE"),
                variantResolver.detectExplicitUnlistedSize(rawExtractText),
                variantResolver.detectExplicitUnlistedSize(normExtractText)
        )));
        summary.put("qty", parseIntegerValue(fields.get("QTY")));
        summary.put("phone", draftOrder != null && isNonBlank(draftOrder.getPhone())
                ? draftOrder.getPhone()
                : fieldValueIfPresent(fields, "PHONE"));
        summary.put("shipping_address", draftOrder != null && isNonBlank(draftOrder.getShippingAddress())
                ? draftOrder.getShippingAddress()
                : fieldValueIfPresent(fields, "ADDR"));
        summary.put("delivery_time", fieldValueIfPresent(fields, "TIME"));
        summary.put("inherited_from_post", inheritedFromPost);
        if (draftOrder != null) {
            summary.put("draft_order_code", draftOrder.getOrderCode());
            summary.put("total_amount_vnd", draftOrder.getTotalAmountVnd());
        }
        if (variantCheck != null && !variantCheck.available()) {
            summary.put("variant_unavailable", true);
            summary.put("variant_unavailable_reason", variantCheck.reason());
            summary.put("available_variants", variantCheck.availableVariantLabels());
        }
        if (extract.getLlmPreprocess() != null && extract.getLlmPreprocess().isChanged()) {
            summary.put("normalized_text", extract.getLlmPreprocess().getNormalizedText());
        }
        try {
            return truncate(objectMapper.writeValueAsString(summary), 4000);
        } catch (Exception ex) {
            log.warn("Failed serializing comment extracted summary: {}", ex.getMessage());
            return null;
        }
    }

    private List<EvidenceSpanRequest> buildSafeEvidenceSpans(
            String fullRawMessage,
            int offsetShift,
            ExtractResponse extract) {
        if (extract.getSpans() == null || extract.getSpans().isEmpty() || !isNonBlank(fullRawMessage)) {
            return Collections.emptyList();
        }
        // When LLM rewrote the whole text, extracted span indices refer to normalized text, not rawMessage
        if (extract.getSpanSourceMode() == SpanSourceMode.NORMALIZED) {
            return Collections.emptyList();
        }
        List<EvidenceSpanRequest> result = new ArrayList<>();
        for (SpanItemResponse span : extract.getSpans()) {
            EntityLabel label = parseEntityLabel(span.getLabel());
            if (label == null) {
                continue;
            }
            int start = span.getStart() + offsetShift;
            int end = span.getEnd() + offsetShift;
            if (!isSpanBoundsValid(start, end, fullRawMessage.length())) {
                continue;
            }
            String actualText = fullRawMessage.substring(start, end);
            if (!isNonBlank(actualText)) {
                continue;
            }
            result.add(EvidenceSpanRequest.builder()
                    .label(label)
                    .startOffset(start)
                    .endOffset(end)
                    .spanText(truncate(actualText, 500))
                    .build());
        }
        return result;
    }

    private String buildConfidenceNote(
            String fallbackReason,
            DraftOrder draftOrder,
            List<String> missingFields,
            VariantAvailabilityCheck variantCheck) {
        List<String> notes = new ArrayList<>();
        if (variantCheck != null && !variantCheck.available()) {
            notes.add("Không tạo đơn nháp: " + variantCheck.reason());
        } else if (draftOrder != null) {
            notes.add(draftOrder.getNeedsManualReview()
                    ? "Đơn " + draftOrder.getOrderCode() + " cần duyệt tay (thiếu: " + String.join(", ", missingFields) + ")"
                    : "Đơn " + draftOrder.getOrderCode() + " đã đủ trường cơ bản");
        } else if (!missingFields.isEmpty()) {
            notes.add("Thiếu/mơ hồ: " + String.join(", ", missingFields));
        }
        if (isNonBlank(fallbackReason)) {
            notes.add("LLM fallback: " + fallbackReason);
        }
        return truncate(String.join(" | ", notes), 500);
    }

    private record VariantAvailabilityCheck(
            boolean available,
            String reason,
            List<String> availableVariantLabels
    ) {
        static VariantAvailabilityCheck ok() {
            return new VariantAvailabilityCheck(true, null, List.of());
        }

        String buildFullErrorMessage() {
            if (availableVariantLabels == null || availableVariantLabels.isEmpty()) {
                return reason;
            }
            return reason + " Phân loại đang mở bán: " + String.join(", ", availableVariantLabels) + ".";
        }
    }

    private String extractPhoneFallback(String rawText) {
        if (!isNonBlank(rawText)) {
            return null;
        }
        Matcher matcher = PHONE_CANDIDATE_PATTERN.matcher(rawText);
        while (matcher.find()) {
            String candidate = matcher.group();
            if (TextUtils.isValidVnPhone(candidate)) {
                return TextUtils.normalizePhone(candidate);
            }
        }
        return null;
    }

    private static EntityLabel parseEntityLabel(String rawLabel) {
        if (!isNonBlank(rawLabel)) {
            return null;
        }
        try {
            return EntityLabel.valueOf(rawLabel.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static boolean isSpanBoundsValid(Integer start, Integer end, int maxLen) {
        return start != null && end != null && start >= 0 && end > start && end <= maxLen;
    }

    private static boolean isFieldFound(Map<String, FieldResultResponse> fields, String key) {
        FieldResultResponse f = fields.get(key);
        return f != null && f.getStatus() == FieldStatus.FOUND;
    }

    private static boolean isFieldKnownOrAmbiguous(Map<String, FieldResultResponse> fields, String key) {
        FieldResultResponse f = fields.get(key);
        return f != null && (f.getStatus() == FieldStatus.FOUND || f.getStatus() == FieldStatus.AMBIGUOUS);
    }

    private static String fieldValueIfFound(Map<String, FieldResultResponse> fields, String key) {
        FieldResultResponse f = fields.get(key);
        return f != null && f.getStatus() == FieldStatus.FOUND ? trimToNull(f.getValue()) : null;
    }

    private static String fieldValueIfPresent(Map<String, FieldResultResponse> fields, String key) {
        FieldResultResponse f = fields.get(key);
        return f != null && f.getStatus() != FieldStatus.MISSING ? trimToNull(f.getValue()) : null;
    }

    private static Integer parseIntegerValue(FieldResultResponse field) {
        if (field == null) {
            return null;
        }
        if (field.getNormalizedValue() instanceof Number n) {
            return n.intValue();
        }
        if (isNonBlank(field.getValue())) {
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

    private static String preferMoreCompleteText(String existing, String incoming, int minCompleteLength) {
        if (!isNonBlank(incoming)) {
            return trimToNull(existing);
        }
        if (!isNonBlank(existing)) {
            return incoming.trim();
        }
        if (existing.trim().length() < minCompleteLength && incoming.trim().length() > existing.trim().length()) {
            return incoming.trim();
        }
        return existing.trim();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (isNonBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static String appendNote(String base, String extra) {
        if (!isNonBlank(base)) {
            return truncate(extra, 500);
        }
        return truncate(base + " | " + extra, 500);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
