package com.example.voie.service.impl;

import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.OrderEvidenceSpan;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.request.CreateDraftOrderRequest;
import com.example.voie.entity.dto.request.DraftOrderItemRequest;
import com.example.voie.entity.dto.request.EvidenceSpanRequest;
import com.example.voie.entity.dto.request.ReviewOrderRequest;
import com.example.voie.entity.dto.response.DraftOrderResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.entity.enums.OrderStatus;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.mapper.DraftOrderMapper;
import com.example.voie.nlp.CatalogVariantResolver;
import com.example.voie.repository.ConversationSessionRepository;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.AuditLogService;
import com.example.voie.service.CustomerService;
import com.example.voie.service.DraftOrderService;
import com.example.voie.service.HitlFeedbackService;
import com.example.voie.utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DraftOrderServiceImpl implements DraftOrderService {

    private static final int MIN_SHIPPING_ADDRESS_LENGTH = 8;

    private final DraftOrderRepository draftOrderRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final CatalogVariantResolver variantResolver;
    private final ConversationSessionRepository conversationSessionRepository;
    private final CustomerService customerService;
    private final AuditLogService auditLogService;
    private final HitlFeedbackService hitlFeedbackService;
    private final DraftOrderMapper draftOrderMapper;

    @Override
    @Transactional
    public DraftOrderResponse createDraftOrder(CreateDraftOrderRequest request) {
        DraftOrder draftOrder = buildDraftOrderEntity(request);
        DraftOrder saved = draftOrderRepository.save(draftOrder);
        linkSourceConversation(request.getSourceConversationId(), saved);
        return draftOrderMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public DraftOrder syncCommentDraftOrder(String existingOrderId, CreateDraftOrderRequest request) {
        DraftOrder order;
        if (existingOrderId != null && !existingOrderId.isBlank()) {
            order = draftOrderRepository.findById(existingOrderId)
                    .orElseThrow(() -> new NotFoundException(ErrorCode.ORD_001));
            applyEditableOrderFields(order, request);
            order.getItems().clear();
            order.getEvidenceSpans().clear();
            populateItemsAndValidation(order, request);
        } else {
            order = buildDraftOrderEntity(request);
        }
        return draftOrderRepository.save(order);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<DraftOrderResponse> getOrders(OrderStatus status, Pageable pageable) {
        Page<DraftOrder> page = draftOrderRepository.findByStatusFilter(status, pageable);
        List<DraftOrderResponse> content = page.getContent().stream()
                .map(draftOrderMapper::toResponse)
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional(readOnly = true)
    public DraftOrderResponse getOrderById(String id) {
        DraftOrder order = draftOrderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORD_001));
        return draftOrderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public DraftOrderResponse updateDraftOrder(String id, CreateDraftOrderRequest request) {
        DraftOrder order = draftOrderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORD_001));
        if (order.getStatus() != OrderStatus.PENDING_REVIEW) {
            throw new BadRequestException(
                    "Chỉ có thể chỉnh sửa đơn hàng đang ở trạng thái Chờ duyệt.",
                    ErrorCode.ORD_002
            );
        }

        HitlFeedbackService.OrderEditSnapshot beforeSnapshot = hitlFeedbackService.snapshotOrder(order);

        applyEditableOrderFields(order, request);
        order.getItems().clear();
        if (request.getEvidenceSpans() != null) {
            order.getEvidenceSpans().clear();
        }
        populateItemsAndValidation(order, request);

        DraftOrder saved = draftOrderRepository.save(order);
        hitlFeedbackService.captureDraftOrderCorrection(beforeSnapshot, saved);
        return draftOrderMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public DraftOrderResponse reviewOrder(String id, ReviewOrderRequest request) {
        DraftOrder order = draftOrderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORD_001));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = request.getStatus();
        validateStatusTransition(currentStatus, targetStatus);

        String actor = resolveActor();
        LocalDateTime now = LocalDateTime.now();

        if (targetStatus == OrderStatus.CONFIRMED) {
            validateOrderReadyToConfirm(order);
            boolean shouldDeduct = currentStatus == OrderStatus.PENDING_REVIEW;
            boolean outOfStockWarning = shouldDeduct && deductInventoryOnConfirm(order);
            StringBuilder noteBuilder = new StringBuilder();
            if (isNonBlank(order.getOrderNote())) {
                noteBuilder.append(order.getOrderNote().trim());
            }
            if (isNonBlank(request.getNote())) {
                if (!noteBuilder.isEmpty()) {
                    noteBuilder.append(" | ");
                }
                noteBuilder.append(request.getNote().trim());
            }
            if (outOfStockWarning) {
                if (!noteBuilder.isEmpty()) {
                    noteBuilder.append(" | ");
                }
                noteBuilder.append("[OUT_OF_STOCK_WARNING] Có sản phẩm hết tồn kho khi chốt, cần báo khách chờ nhập.");
            }
            order.setOrderNote(noteBuilder.isEmpty() ? null : noteBuilder.toString());
            order.setNeedsManualReview(false);
            if (shouldDeduct) {
                customerService.recordConfirmedOrderCustomer(
                        order.getPhone(),
                        order.getCustomerName(),
                        order.getShippingAddress()
                );
            }
        } else if (targetStatus == OrderStatus.RETURN_REQUESTED) {
            if (isNonBlank(request.getNote())) {
                order.setReturnReason(trimToNull(request.getNote()));
            }
            order.setNeedsManualReview(true);
        } else if (targetStatus == OrderStatus.RETURNED) {
            if (currentStatus == OrderStatus.CONFIRMED || currentStatus == OrderStatus.RETURN_REQUESTED) {
                restoreInventoryOnCancel(order);
                customerService.revertConfirmedOrderCustomer(order.getPhone());
            }
            String reason = firstNonBlank(trimToNull(request.getNote()), order.getReturnReason());
            order.setReturnReason(reason);
            order.setCancelReason(reason);
            order.setCancelledBy(actor);
            order.setCancelledAt(now);
            order.setNeedsManualReview(false);
        } else if (targetStatus == OrderStatus.CANCELLED) {
            if (currentStatus == OrderStatus.CONFIRMED || currentStatus == OrderStatus.RETURN_REQUESTED) {
                restoreInventoryOnCancel(order);
                customerService.revertConfirmedOrderCustomer(order.getPhone());
            }
            order.setCancelReason(trimToNull(request.getNote()));
            order.setCancelledBy(actor);
            order.setCancelledAt(now);
            order.setNeedsManualReview(false);
        } else if (targetStatus == OrderStatus.REJECTED) {
            if (isNonBlank(request.getNote())) {
                order.setOrderNote(request.getNote().trim());
            }
            order.setNeedsManualReview(false);
        }

        order.setStatus(targetStatus);
        order.setReviewedBy(actor);
        order.setReviewedAt(now);

        DraftOrder saved = draftOrderRepository.save(order);
        syncLinkedConversationsOnOrderReview(saved, targetStatus);
        auditLogService.record(
                "ORDER",
                "ORDER_" + targetStatus.name(),
                "DraftOrder",
                saved.getId(),
                "Chuyển đơn #" + saved.getOrderCode() + " từ " + currentStatus + " sang " + targetStatus,
                java.util.Map.of("status", currentStatus.name(), "order_code", saved.getOrderCode()),
                java.util.Map.of(
                        "status", targetStatus.name(),
                        "order_code", saved.getOrderCode(),
                        "total_amount_vnd", saved.getTotalAmountVnd() != null ? saved.getTotalAmountVnd() : 0,
                        "cancel_reason", saved.getCancelReason() != null ? saved.getCancelReason() : ""
                )
        );
        return draftOrderMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public DraftOrderResponse exchangeOrder(String originalOrderId, CreateDraftOrderRequest request) {
        DraftOrder original = draftOrderRepository.findById(originalOrderId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORD_001));
        OrderStatus originalStatus = original.getStatus();

        if (originalStatus == OrderStatus.PENDING_REVIEW) {
            HitlFeedbackService.OrderEditSnapshot beforeSnapshot = hitlFeedbackService.snapshotOrder(original);
            applyEditableOrderFields(original, request);
            if (!isNonBlank(original.getCustomerName())) original.setCustomerName(beforeSnapshot.customerName());
            if (!isNonBlank(original.getPhone())) original.setPhone(beforeSnapshot.phone());
            if (!isNonBlank(original.getShippingAddress())) original.setShippingAddress(beforeSnapshot.shippingAddress());
            original.setOrderType("EXCHANGE");
            original.getItems().clear();
            if (request.getEvidenceSpans() != null) {
                original.getEvidenceSpans().clear();
            }
            populateItemsAndValidation(original, request);
            DraftOrder saved = draftOrderRepository.save(original);
            hitlFeedbackService.captureDraftOrderCorrection(beforeSnapshot, saved);
            linkSourceConversation(request.getSourceConversationId(), saved);
            auditLogService.record(
                    "ORDER",
                    "ORDER_EXCHANGE_UPDATE",
                    "DraftOrder",
                    saved.getId(),
                    "Cập nhật đổi mẫu cho đơn chờ duyệt #" + saved.getOrderCode(),
                    java.util.Map.of("order_code", saved.getOrderCode(), "status", originalStatus.name()),
                    java.util.Map.of("order_code", saved.getOrderCode(), "order_type", "EXCHANGE")
            );
            return draftOrderMapper.toResponse(saved);
        }

        if (originalStatus != OrderStatus.CONFIRMED && originalStatus != OrderStatus.RETURN_REQUESTED) {
            throw new BadRequestException(
                    "Chỉ hỗ trợ đổi mẫu từ đơn hàng đang Chờ duyệt, Đã chốt hoặc Yêu cầu trả hàng.",
                    ErrorCode.ORD_002
            );
        }

        String actor = resolveActor();
        LocalDateTime now = LocalDateTime.now();
        restoreInventoryOnCancel(original);
        customerService.revertConfirmedOrderCustomer(original.getPhone());

        String exchangeReason = "Đổi sang mẫu sản phẩm mới";
        original.setStatus(OrderStatus.RETURNED);
        original.setReturnReason(exchangeReason);
        original.setCancelReason(exchangeReason);
        original.setCancelledBy(actor);
        original.setCancelledAt(now);
        original.setReviewedBy(actor);
        original.setReviewedAt(now);
        original.setNeedsManualReview(false);
        draftOrderRepository.save(original);

        CreateDraftOrderRequest exchangeReq = CreateDraftOrderRequest.builder()
                .rawMessage(request.getRawMessage())
                .customerName(firstNonBlank(trimToNull(request.getCustomerName()), original.getCustomerName()))
                .phone(firstNonBlank(trimToNull(request.getPhone()), original.getPhone()))
                .shippingAddress(firstNonBlank(trimToNull(request.getShippingAddress()), original.getShippingAddress()))
                .deliveryTime(firstNonBlank(trimToNull(request.getDeliveryTime()), original.getDeliveryTime()))
                .priceNote(trimToNull(request.getPriceNote()))
                .orderNote(appendExchangeNote(request.getOrderNote(), original.getOrderCode()))
                .extractionEngine(request.getExtractionEngine())
                .sourceConversationId(request.getSourceConversationId())
                .orderType("EXCHANGE")
                .exchangeFromOrderId(original.getId())
                .items(request.getItems())
                .evidenceSpans(request.getEvidenceSpans())
                .build();

        DraftOrder newOrder = buildDraftOrderEntity(exchangeReq);
        newOrder.setExchangeFromOrderId(original.getId());
        newOrder.setExchangeFromOrderCode(original.getOrderCode());
        newOrder.setOrderType("EXCHANGE");
        DraftOrder savedNewOrder = draftOrderRepository.save(newOrder);

        linkSourceConversation(request.getSourceConversationId(), savedNewOrder);
        auditLogService.record(
                "ORDER",
                "ORDER_EXCHANGED",
                "DraftOrder",
                savedNewOrder.getId(),
                "Đổi đơn #" + original.getOrderCode() + " sang đơn mới #" + savedNewOrder.getOrderCode(),
                java.util.Map.of("original_order_code", original.getOrderCode(), "original_status", originalStatus.name()),
                java.util.Map.of("new_order_code", savedNewOrder.getOrderCode(), "order_type", "EXCHANGE")
        );
        return draftOrderMapper.toResponse(savedNewOrder);
    }

    private void syncLinkedConversationsOnOrderReview(DraftOrder order, OrderStatus targetStatus) {
        List<ConversationSession> linkedSessions = conversationSessionRepository.findByLinkedDraftOrder_Id(order.getId());
        if (linkedSessions.isEmpty()) {
            return;
        }
        for (ConversationSession session : linkedSessions) {
            if (targetStatus == OrderStatus.RETURN_REQUESTED) {
                session.setStatus(ConversationStatus.OPEN);
                int unread = session.getUnreadCount() != null ? session.getUnreadCount() : 0;
                session.setUnreadCount(unread + 1);
                conversationSessionRepository.save(session);
            } else if (targetStatus == OrderStatus.CONFIRMED
                    || targetStatus == OrderStatus.REJECTED
                    || targetStatus == OrderStatus.CANCELLED
                    || targetStatus == OrderStatus.RETURNED) {
                session.setStatus(ConversationStatus.CLOSED);
                session.setUnreadCount(0);
                conversationSessionRepository.save(session);
            }
        }
    }

    private DraftOrder buildDraftOrderEntity(CreateDraftOrderRequest request) {
        String normalizedPhone = normalizePhoneOrNull(request.getPhone());
        String exchangeFromCode = null;
        if (isNonBlank(request.getExchangeFromOrderId())) {
            exchangeFromCode = draftOrderRepository.findById(request.getExchangeFromOrderId().trim())
                    .map(DraftOrder::getOrderCode)
                    .orElse(null);
        }
        DraftOrder order = DraftOrder.builder()
                .orderCode(generateUniqueOrderCode())
                .rawMessage(request.getRawMessage().trim())
                .customerName(trimToNull(request.getCustomerName()))
                .phone(normalizedPhone)
                .shippingAddress(trimToNull(request.getShippingAddress()))
                .deliveryTime(trimToNull(request.getDeliveryTime()))
                .priceNote(trimToNull(request.getPriceNote()))
                .orderNote(trimToNull(request.getOrderNote()))
                .status(OrderStatus.PENDING_REVIEW)
                .orderType(isNonBlank(request.getOrderType()) ? request.getOrderType().trim().toUpperCase(Locale.ROOT) : "STANDARD")
                .exchangeFromOrderId(trimToNull(request.getExchangeFromOrderId()))
                .exchangeFromOrderCode(exchangeFromCode)
                .extractionEngine(isNonBlank(request.getExtractionEngine())
                        ? request.getExtractionEngine().trim()
                        : "M3_hybrid_ner_norm")
                .needsManualReview(true)
                .build();

        populateItemsAndValidation(order, request);
        return order;
    }

    private void populateItemsAndValidation(DraftOrder order, CreateDraftOrderRequest request) {
        String rawMessage = request.getRawMessage();
        int rawLength = rawMessage != null ? rawMessage.length() : 0;

        if (request.getEvidenceSpans() != null) {
            for (EvidenceSpanRequest spanReq : request.getEvidenceSpans()) {
                if (spanReq.getStartOffset() == null || spanReq.getEndOffset() == null
                        || spanReq.getStartOffset() < 0
                        || spanReq.getEndOffset() <= spanReq.getStartOffset()
                        || spanReq.getEndOffset() > rawLength) {
                    throw new BadRequestException(ErrorCode.ORD_004);
                }
                order.addEvidenceSpan(OrderEvidenceSpan.builder()
                        .label(spanReq.getLabel())
                        .startOffset(spanReq.getStartOffset())
                        .endOffset(spanReq.getEndOffset())
                        .spanText(spanReq.getSpanText())
                        .confidence(spanReq.getConfidence())
                        .build());
            }
        }

        int computedTotal = 0;
        boolean hasPricedItem = false;
        boolean hasReviewFlag = !TextUtils.isValidVnPhone(order.getPhone())
                || order.getShippingAddress() == null
                || order.getShippingAddress().trim().length() < MIN_SHIPPING_ADDRESS_LENGTH;

        for (DraftOrderItemRequest itemReq : request.getItems()) {
            if (itemReq.getQuantity() != null && itemReq.getQuantity() <= 0) {
                throw new BadRequestException(ErrorCode.ORD_003);
            }

            ResolvedCatalogSelection resolved = resolveCatalogSelection(itemReq);
            String sku = isNonBlank(itemReq.getSku()) ? itemReq.getSku().trim() : resolved.sku();
            String categoryCode = isNonBlank(itemReq.getCategoryCode())
                    ? itemReq.getCategoryCode().trim()
                    : resolved.categoryCode();
            String variantId = isNonBlank(itemReq.getVariantId())
                    ? itemReq.getVariantId().trim()
                    : resolved.variantId();
            Integer unitPriceVnd = itemReq.getUnitPriceVnd() != null
                    ? itemReq.getUnitPriceVnd()
                    : resolved.unitPriceVnd();

            FieldStatus qtyStatus = itemReq.getQuantity() != null && itemReq.getQuantity() > 0
                    ? FieldStatus.FOUND
                    : FieldStatus.MISSING;
            FieldStatus skuStatus = itemReq.getSkuStatus() != null
                    ? itemReq.getSkuStatus()
                    : (isNonBlank(sku) ? FieldStatus.FOUND : FieldStatus.MISSING);

            if (skuStatus != FieldStatus.FOUND || qtyStatus != FieldStatus.FOUND || resolved.outOfStock()) {
                hasReviewFlag = true;
            }
            if (itemReq.getQuantity() != null && itemReq.getQuantity() > 0 && unitPriceVnd != null) {
                computedTotal += itemReq.getQuantity() * unitPriceVnd;
                hasPricedItem = true;
            }

            order.addItem(DraftOrderItem.builder()
                    .sku(sku)
                    .variantId(variantId)
                    .categoryCode(categoryCode)
                    .rawProductText(itemReq.getRawProductText().trim())
                    .quantity(itemReq.getQuantity())
                    .quantityStatus(qtyStatus)
                    .color(trimToNull(itemReq.getColor()))
                    .size(trimToNull(itemReq.getSize()))
                    .unitPriceVnd(unitPriceVnd)
                    .skuStatus(skuStatus)
                    .build());
        }

        order.setTotalAmountVnd(hasPricedItem ? computedTotal : null);
        order.setNeedsManualReview(hasReviewFlag);
    }

    private ResolvedCatalogSelection resolveCatalogSelection(DraftOrderItemRequest itemReq) {
        ProductVariant variant = null;
        Product product = null;
        Integer resolvedPriceVnd = null;

        if (isNonBlank(itemReq.getVariantId())) {
            variant = productVariantRepository.findById(itemReq.getVariantId().trim()).orElse(null);
            if (variant != null) {
                product = variant.getProduct();
                resolvedPriceVnd = variant.getPriceVnd();
                if (!Boolean.TRUE.equals(variant.getActive())) {
                    throw new BadRequestException(
                            "Biến thể " + variant.getVariantSku() + " hiện đang tạm ngưng bán.",
                            ErrorCode.VAR_003
                    );
                }
            }
        }
        if (product == null && isNonBlank(itemReq.getSku())) {
            product = productRepository.findBySkuWithCategory(itemReq.getSku().trim()).orElse(null);
        }
        if (product != null) {
            CatalogVariantResolver.ResolvedVariantCheck variantCheck =
                    variantResolver.validateSelection(product, itemReq.getColor(), itemReq.getSize());
            if (!variantCheck.available()) {
                String availableHint = variantCheck.availableVariantLabels().isEmpty()
                        ? ""
                        : " Phân loại đang mở bán: " + String.join(", ", variantCheck.availableVariantLabels()) + ".";
                throw new BadRequestException(variantCheck.unavailableReason() + availableHint, ErrorCode.VAR_003);
            }
            if (variant == null) {
                variant = variantCheck.matchedVariant();
            }
            resolvedPriceVnd = variant != null ? variant.getPriceVnd() : variantCheck.suggestedPriceVnd();
        }

        int qty = itemReq.getQuantity() != null ? itemReq.getQuantity() : 0;
        boolean outOfStock = false;
        if (variant != null) {
            int stock = variant.getStockQuantity() != null ? variant.getStockQuantity() : 0;
            outOfStock = !Boolean.TRUE.equals(variant.getActive()) || stock <= 0 || (qty > 0 && stock < qty);
        }

        return new ResolvedCatalogSelection(
                product != null ? product.getSku() : null,
                product != null && product.getCategory() != null ? product.getCategory().getCategoryCode() : null,
                variant != null ? variant.getId() : null,
                resolvedPriceVnd,
                outOfStock
        );
    }

    private boolean deductInventoryOnConfirm(DraftOrder order) {
        boolean outOfStockWarning = false;
        for (DraftOrderItem item : order.getItems()) {
            Optional<ProductVariant> variantOpt = findVariantForItem(item);
            if (variantOpt.isEmpty()) {
                continue;
            }
            ProductVariant variant = variantOpt.get();
            int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 0;
            int currentStock = variant.getStockQuantity() != null ? variant.getStockQuantity() : 0;
            if (!Boolean.TRUE.equals(variant.getActive()) || currentStock <= 0 || currentStock < qty) {
                outOfStockWarning = true;
            }
            if (qty > 0) {
                variant.setStockQuantity(Math.max(0, currentStock - qty));
                productVariantRepository.save(variant);
            }
        }
        return outOfStockWarning;
    }

    private void restoreInventoryOnCancel(DraftOrder order) {
        for (DraftOrderItem item : order.getItems()) {
            Optional<ProductVariant> variantOpt = findVariantForItem(item);
            if (variantOpt.isEmpty()) {
                continue;
            }
            ProductVariant variant = variantOpt.get();
            int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 0;
            if (qty > 0) {
                int currentStock = variant.getStockQuantity() != null ? variant.getStockQuantity() : 0;
                variant.setStockQuantity(currentStock + qty);
                productVariantRepository.save(variant);
            }
        }
    }

    private Optional<ProductVariant> findVariantForItem(DraftOrderItem item) {
        if (isNonBlank(item.getVariantId())) {
            Optional<ProductVariant> byId = productVariantRepository.findById(item.getVariantId());
            if (byId.isPresent()) {
                return byId;
            }
        }
        if (isNonBlank(item.getSku()) && isNonBlank(item.getColor()) && isNonBlank(item.getSize())) {
            Optional<Product> productOpt = productRepository.findBySkuWithCategory(item.getSku());
            if (productOpt.isPresent()) {
                return variantResolver.findVariant(productOpt.get(), item.getColor(), item.getSize());
            }
        }
        return Optional.empty();
    }

    private void linkSourceConversation(String sourceConversationId, DraftOrder savedOrder) {
        if (!isNonBlank(sourceConversationId)) {
            return;
        }
        ConversationSession session = conversationSessionRepository.findById(sourceConversationId.trim())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy phiên hội thoại nguồn", ErrorCode.COM_004));
        session.setLinkedDraftOrder(savedOrder);
        session.setStatus(ConversationStatus.CONVERTED_TO_ORDER);
        session.setUnreadCount(0);
        session.setLastMessageAt(LocalDateTime.now());
        conversationSessionRepository.save(session);
    }

    private void validateStatusTransition(OrderStatus current, OrderStatus target) {
        if (current == null || target == null || current == target) {
            throw new BadRequestException(ErrorCode.ORD_002);
        }
        boolean allowed = switch (current) {
            case PENDING_REVIEW -> target == OrderStatus.CONFIRMED
                    || target == OrderStatus.REJECTED
                    || target == OrderStatus.CANCELLED;
            case CONFIRMED -> target == OrderStatus.CANCELLED
                    || target == OrderStatus.RETURN_REQUESTED
                    || target == OrderStatus.RETURNED;
            case RETURN_REQUESTED -> target == OrderStatus.RETURNED
                    || target == OrderStatus.CONFIRMED
                    || target == OrderStatus.CANCELLED;
            case RETURNED, REJECTED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new BadRequestException(ErrorCode.ORD_002);
        }
    }

    private void validateOrderReadyToConfirm(DraftOrder order) {
        String normalizedPhone = TextUtils.normalizePhone(order.getPhone());
        if (!TextUtils.isValidVnPhone(normalizedPhone)) {
            throw new BadRequestException(
                    "Đơn hàng chưa có số điện thoại Việt Nam hợp lệ (10 số). Vui lòng bổ sung SĐT trước khi chốt đơn để lưu khách hàng CRM.",
                    ErrorCode.COM_001
            );
        }
        order.setPhone(normalizedPhone);
        if (!isNonBlank(order.getShippingAddress())
                || order.getShippingAddress().trim().length() < MIN_SHIPPING_ADDRESS_LENGTH) {
            throw new BadRequestException(
                    "Đơn hàng chưa có địa chỉ giao hàng rõ ràng (tối thiểu 8 ký tự). Vui lòng bổ sung địa chỉ trước khi chốt đơn.",
                    ErrorCode.COM_001
            );
        }
    }

    private void applyEditableOrderFields(DraftOrder order, CreateDraftOrderRequest request) {
        if (isNonBlank(request.getRawMessage())) {
            order.setRawMessage(request.getRawMessage().trim());
        }
        order.setCustomerName(trimToNull(request.getCustomerName()));
        order.setPhone(normalizePhoneOrNull(request.getPhone()));
        order.setShippingAddress(trimToNull(request.getShippingAddress()));
        order.setDeliveryTime(trimToNull(request.getDeliveryTime()));
        order.setPriceNote(trimToNull(request.getPriceNote()));
        order.setOrderNote(trimToNull(request.getOrderNote()));
        if (isNonBlank(request.getExtractionEngine())) {
            order.setExtractionEngine(request.getExtractionEngine().trim());
        }
    }

    private String generateUniqueOrderCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String prefix = "VOIE-" + datePart + "-";
        long seq = draftOrderRepository.countByOrderCodeStartingWith(prefix) + 1;
        String candidate = prefix + String.format("%04d", seq);
        if (!draftOrderRepository.existsByOrderCode(candidate)) {
            return candidate;
        }
        return prefix + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private String resolveActor() {
        String username = SecurityUtils.getCurrentUsername();
        return isNonBlank(username) ? username : "system";
    }

    private String normalizePhoneOrNull(String rawPhone) {
        if (!isNonBlank(rawPhone)) {
            return null;
        }
        String normalized = TextUtils.normalizePhone(rawPhone);
        return normalized.isBlank() ? rawPhone.trim() : normalized;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (isNonBlank(v)) {
                return v.trim();
            }
        }
        return null;
    }

    private String appendExchangeNote(String note, String originalCode) {
        String prefix = "Đổi mẫu từ đơn #" + originalCode;
        if (!isNonBlank(note)) {
            return prefix;
        }
        return note.contains(originalCode) ? note.trim() : prefix + " | " + note.trim();
    }

    private boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private record ResolvedCatalogSelection(
            String sku,
            String categoryCode,
            String variantId,
            Integer unitPriceVnd,
            boolean outOfStock
    ) {
    }
}
