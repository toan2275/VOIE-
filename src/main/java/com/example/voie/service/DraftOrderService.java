package com.example.voie.service;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.dto.request.CreateDraftOrderRequest;
import com.example.voie.entity.dto.request.ReviewOrderRequest;
import com.example.voie.entity.dto.response.DraftOrderResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.OrderStatus;
import org.springframework.data.domain.Pageable;

public interface DraftOrderService {

    DraftOrderResponse createDraftOrder(CreateDraftOrderRequest request);

    DraftOrder syncCommentDraftOrder(String existingOrderId, CreateDraftOrderRequest request);

    PageResponse<DraftOrderResponse> getOrders(OrderStatus status, Pageable pageable);

    DraftOrderResponse getOrderById(String id);

    DraftOrderResponse updateDraftOrder(String id, CreateDraftOrderRequest request);

    DraftOrderResponse exchangeOrder(String originalOrderId, CreateDraftOrderRequest request);

    DraftOrderResponse reviewOrder(String id, ReviewOrderRequest request);
}
