package com.example.voie.service;

import com.example.voie.entity.dto.request.UpsertCustomerRequest;
import com.example.voie.entity.dto.response.CustomerResponse;
import com.example.voie.entity.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface CustomerService {
    PageResponse<CustomerResponse> getCustomers(String keyword, Pageable pageable);

    CustomerResponse lookupByPhone(String rawPhone);

    CustomerResponse upsertCustomer(UpsertCustomerRequest request);

    void recordConfirmedOrderCustomer(String rawPhone, String fullName, String shippingAddress);

    void revertConfirmedOrderCustomer(String rawPhone);
}
