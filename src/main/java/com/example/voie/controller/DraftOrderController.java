package com.example.voie.controller;

import com.example.voie.entity.dto.request.CreateDraftOrderRequest;
import com.example.voie.entity.dto.request.ReviewOrderRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.DraftOrderResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.OrderStatus;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.DraftOrderService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Draft Orders", description = "Draft order persistence and operator HITL review")
@RateLimit(key = "orders", limit = 60, duration = 60, type = RateLimitType.USER)
public class DraftOrderController {

    private final DraftOrderService draftOrderService;

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_CREATE')")
    @Operation(summary = "Create a draft order from extracted customer message data")
    public ResponseEntity<BaseResponse<DraftOrderResponse>> createDraftOrder(
            @Valid @RequestBody CreateDraftOrderRequest request) {
        DraftOrderResponse created = draftOrderService.createDraftOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.success(created, "Tạo đơn hàng nháp thành công"));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "List draft orders with optional status filter")
    public ResponseEntity<BaseResponse<PageResponse<DraftOrderResponse>>> getOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(BaseResponse.success(draftOrderService.getOrders(status, pageable)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "Get a draft order by ID")
    public ResponseEntity<BaseResponse<DraftOrderResponse>> getOrderById(@PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.success(draftOrderService.getOrderById(id)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW') or hasAuthority('PERM_ORDER_CREATE')")
    @Operation(summary = "Update a pending draft order's customer info and product items")
    public ResponseEntity<BaseResponse<DraftOrderResponse>> updateDraftOrder(
            @PathVariable String id,
            @Valid @RequestBody CreateDraftOrderRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                draftOrderService.updateDraftOrder(id, request),
                "Cập nhật thông tin đơn hàng thành công"));
    }

    @PostMapping("/{id}/exchange")
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW') or hasAuthority('PERM_ORDER_CREATE')")
    @Operation(summary = "Exchange an existing order to another model/variant (marks confirmed original RETURNED and creates exchange draft order)")
    public ResponseEntity<BaseResponse<DraftOrderResponse>> exchangeOrder(
            @PathVariable String id,
            @Valid @RequestBody CreateDraftOrderRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                draftOrderService.exchangeOrder(id, request),
                "Đã xử lý đổi đơn sang mẫu sản phẩm mới"));
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "Confirm or reject a pending draft order")
    public ResponseEntity<BaseResponse<DraftOrderResponse>> reviewOrder(
            @PathVariable String id,
            @Valid @RequestBody ReviewOrderRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                draftOrderService.reviewOrder(id, request),
                "Cập nhật trạng thái đơn hàng thành công"));
    }
}
