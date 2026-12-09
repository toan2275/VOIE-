package com.example.voie.service.impl;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.dto.request.CreateDraftOrderRequest;
import com.example.voie.entity.dto.request.ReviewOrderRequest;
import com.example.voie.entity.dto.response.DraftOrderResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.OrderStatus;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.service.DraftOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DraftOrderServiceImpl implements DraftOrderService {

    private final DraftOrderRepository draftOrderRepository;

    @Override
    public DraftOrderResponse createDraftOrder(CreateDraftOrderRequest request) {
        // TODO: Triển khai tạo đơn hàng nháp kèm items và evidence spans
        return DraftOrderResponse.builder()
                .rawMessage(request.getRawMessage())
                .customerName(request.getCustomerName())
                .phone(request.getPhone())
                .shippingAddress(request.getShippingAddress())
                .status(OrderStatus.PENDING_REVIEW)
                .items(List.of())
                .evidenceSpans(List.of())
                .build();
    }

    @Override
    public DraftOrder syncCommentDraftOrder(String existingOrderId, CreateDraftOrderRequest request) {
        // TODO: Triển khai đồng bộ đơn hàng nháp từ chuỗi bình luận
        return null;
    }

    @Override
    public PageResponse<DraftOrderResponse> getOrders(OrderStatus status, Pageable pageable) {
        // TODO: Triển khai lọc & phân trang đơn hàng nháp
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public DraftOrderResponse getOrderById(String id) {
        // TODO: Triển khai chi tiết đơn hàng nháp theo ID
        return DraftOrderResponse.builder()
                .id(id)
                .status(OrderStatus.PENDING_REVIEW)
                .items(List.of())
                .evidenceSpans(List.of())
                .build();
    }

    @Override
    public DraftOrderResponse reviewOrder(String id, ReviewOrderRequest request) {
        // TODO: Triển khai duyệt xác nhận / từ chối HITL có @Version
        return DraftOrderResponse.builder()
                .id(id)
                .status(request.getStatus())
                .orderNote(request.getNote())
                .items(List.of())
                .evidenceSpans(List.of())
                .build();
    }
}
