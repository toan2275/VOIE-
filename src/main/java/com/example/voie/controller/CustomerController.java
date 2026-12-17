package com.example.voie.controller;

import com.example.voie.entity.dto.request.UpsertCustomerRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.CustomerResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.CustomerService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@Tag(name = "Customers CRM", description = "Customer directory by normalized phone number & order history")
@RateLimit(key = "customers", limit = 60, duration = 60, type = RateLimitType.USER)
public class CustomerController {

    private final CustomerService customerService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "Search CRM customers by keyword, code, or normalized phone")
    public BaseResponse<PageResponse<CustomerResponse>> getCustomers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return BaseResponse.success(customerService.getCustomers(keyword, PageRequest.of(page, size)));
    }

    @GetMapping("/lookup")
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "Lookup an existing CRM customer by normalized Vietnamese phone number")
    public BaseResponse<CustomerResponse> lookupCustomerByPhone(@RequestParam String phone) {
        return BaseResponse.success(customerService.lookupByPhone(phone));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_CREATE')")
    @Operation(summary = "Create or update a CRM customer profile by normalized Vietnamese phone number")
    public BaseResponse<CustomerResponse> upsertCustomer(@Valid @RequestBody UpsertCustomerRequest request) {
        return BaseResponse.success(customerService.upsertCustomer(request), "Lưu hồ sơ khách hàng CRM thành công");
    }
}
