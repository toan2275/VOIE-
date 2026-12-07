package com.example.voie.service.impl;

import com.example.voie.entity.dto.response.ReportSummaryResponse;
import com.example.voie.repository.CustomerRepository;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.SalePostRepository;
import com.example.voie.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final DraftOrderRepository draftOrderRepository;
    private final SalePostRepository salePostRepository;
    private final PostCommentRepository postCommentRepository;
    private final CustomerRepository customerRepository;

    @Override
    public ReportSummaryResponse getOperationalSummary() {
        // TODO: Triển khai query tổng hợp thống kê theo ngày, nhân viên, lỗi trường NLP
        return ReportSummaryResponse.builder()
                .totalDraftOrders(draftOrderRepository.count())
                .confirmedOrders(0L)
                .pendingOrders(0L)
                .rejectedOrders(0L)
                .totalSalePosts(salePostRepository.count())
                .totalCommentsProcessed(postCommentRepository.count())
                .totalCustomers(customerRepository.count())
                .fieldErrorBreakdown(Map.of())
                .build();
    }
}
