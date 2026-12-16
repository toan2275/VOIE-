package com.example.voie.service.impl;

import com.example.voie.entity.Customer;
import com.example.voie.entity.dto.request.UpsertCustomerRequest;
import com.example.voie.entity.dto.response.CustomerResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.repository.CustomerRepository;
import com.example.voie.service.CustomerService;
import com.example.voie.utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private static final String TIER_BRONZE = "BRONZE";
    private static final String TIER_SILVER = "SILVER";
    private static final String TIER_GOLD = "GOLD";
    private static final String TIER_DIAMOND = "DIAMOND";
    private static final int MIN_CLEAR_ADDRESS_LENGTH = 8;

    private final CustomerRepository customerRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> getCustomers(String keyword, Pageable pageable) {
        String normalizedKeyword = normalizeSearchKeyword(keyword);
        Page<Customer> page = customerRepository.searchCustomers(normalizedKeyword, pageable);
        List<CustomerResponse> content = page.getContent().stream()
                .map(this::toResponse)
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse lookupByPhone(String rawPhone) {
        String normalizedPhone = TextUtils.normalizePhone(rawPhone);
        if (!TextUtils.isValidVnPhone(normalizedPhone)) {
            return null;
        }
        return customerRepository.findByPhone(normalizedPhone)
                .map(this::toResponse)
                .orElse(null);
    }

    @Override
    @Transactional
    public CustomerResponse upsertCustomer(UpsertCustomerRequest request) {
        String normalizedPhone = TextUtils.normalizePhone(request.getPhone());
        if (!TextUtils.isValidVnPhone(normalizedPhone)) {
            throw new BadRequestException("Số điện thoại Việt Nam không hợp lệ", ErrorCode.COM_001);
        }

        Customer customer = customerRepository.findByPhone(normalizedPhone)
                .orElseGet(() -> Customer.builder()
                        .customerCode(generateCustomerCode())
                        .phone(normalizedPhone)
                        .tier(TIER_BRONZE)
                        .totalOrders(0)
                        .build());

        if (isNonBlank(request.getFullName())) {
            customer.setFullName(request.getFullName().trim());
        }
        if (isNonBlank(request.getEmail())) {
            customer.setEmail(request.getEmail().trim());
        }
        if (isNonBlank(request.getDefaultAddress())) {
            customer.setDefaultAddress(request.getDefaultAddress().trim());
        }
        if (isNonBlank(request.getTier())) {
            customer.setTier(normalizeTier(request.getTier()));
        }
        if (isNonBlank(request.getNote())) {
            customer.setNote(request.getNote().trim());
        }

        Customer saved = customerRepository.save(customer);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void recordConfirmedOrderCustomer(String rawPhone, String fullName, String shippingAddress) {
        String normalizedPhone = TextUtils.normalizePhone(rawPhone);
        if (!TextUtils.isValidVnPhone(normalizedPhone)) {
            return;
        }
        Customer customer = customerRepository.findByPhone(normalizedPhone)
                .orElseGet(() -> Customer.builder()
                        .customerCode(generateCustomerCode())
                        .phone(normalizedPhone)
                        .tier(TIER_BRONZE)
                        .totalOrders(0)
                        .build());

        if (!isNonBlank(customer.getFullName()) && isNonBlank(fullName)) {
            customer.setFullName(fullName.trim());
        }
        if (isNonBlank(shippingAddress)) {
            String trimmedAddress = shippingAddress.trim();
            if (!isNonBlank(customer.getDefaultAddress()) || trimmedAddress.length() >= MIN_CLEAR_ADDRESS_LENGTH) {
                customer.setDefaultAddress(trimmedAddress);
            }
        }
        int nextTotal = (customer.getTotalOrders() != null ? customer.getTotalOrders() : 0) + 1;
        customer.setTotalOrders(nextTotal);
        customer.setTier(resolveTierByOrderCount(nextTotal));
        customerRepository.save(customer);
    }

    @Override
    @Transactional
    public void revertConfirmedOrderCustomer(String rawPhone) {
        String normalizedPhone = TextUtils.normalizePhone(rawPhone);
        if (!TextUtils.isValidVnPhone(normalizedPhone)) {
            return;
        }
        customerRepository.findByPhone(normalizedPhone).ifPresent(customer -> {
            int currentTotal = customer.getTotalOrders() != null ? customer.getTotalOrders() : 0;
            int nextTotal = Math.max(0, currentTotal - 1);
            customer.setTotalOrders(nextTotal);
            customer.setTier(resolveTierByOrderCount(nextTotal));
            customerRepository.save(customer);
        });
    }

    private String resolveTierByOrderCount(int totalOrders) {
        if (totalOrders >= 10) {
            return TIER_DIAMOND;
        }
        if (totalOrders >= 6) {
            return TIER_GOLD;
        }
        if (totalOrders >= 3) {
            return TIER_SILVER;
        }
        return TIER_BRONZE;
    }

    private String normalizeTier(String rawTier) {
        return switch (rawTier.trim().toUpperCase()) {
            case TIER_DIAMOND -> TIER_DIAMOND;
            case TIER_GOLD, "VIP" -> TIER_GOLD;
            case TIER_SILVER, "RETURNING" -> TIER_SILVER;
            default -> TIER_BRONZE;
        };
    }

    private String normalizeSearchKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.startsWith("+84") || trimmed.startsWith("84")) {
            return TextUtils.normalizePhone(trimmed);
        }
        return trimmed;
    }

    private String generateCustomerCode() {
        return "CUST-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    private boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private CustomerResponse toResponse(Customer customer) {
        return CustomerResponse.builder()
                .id(customer.getId())
                .customerCode(customer.getCustomerCode())
                .fullName(customer.getFullName())
                .phone(customer.getPhone())
                .email(customer.getEmail())
                .defaultAddress(customer.getDefaultAddress())
                .tier(customer.getTier())
                .totalOrders(customer.getTotalOrders())
                .note(customer.getNote())
                .build();
    }
}
