package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.UpsertCustomerRequest;
import com.example.voie.entity.dto.response.CustomerResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.repository.CustomerRepository;
import com.example.voie.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;

    @Override
    public PageResponse<CustomerResponse> getCustomers(String keyword, Pageable pageable) {
        // TODO: Triển khai tìm kiếm & phân trang hồ sơ khách hàng theo SĐT/tên
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public CustomerResponse upsertCustomer(UpsertCustomerRequest request) {
        // TODO: Triển khai tạo/cập nhật khách hàng theo SĐT chuẩn
        return CustomerResponse.builder()
                .fullName(request.getFullName())
                .phone(request.getPhone())
                .email(request.getEmail())
                .defaultAddress(request.getDefaultAddress())
                .tier(request.getTier())
                .totalOrders(0)
                .note(request.getNote())
                .build();
    }
}
