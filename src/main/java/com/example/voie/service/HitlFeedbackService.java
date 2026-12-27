package com.example.voie.service;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.dto.request.CreateHitlFeedbackRequest;
import com.example.voie.entity.dto.request.ExportHitlDatasetRequest;
import com.example.voie.entity.dto.response.HitlFeedbackExportResponse;
import com.example.voie.entity.dto.response.HitlFeedbackResponse;
import com.example.voie.entity.dto.response.HitlFeedbackSummaryResponse;
import com.example.voie.entity.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface HitlFeedbackService {

    record OrderItemSnapshot(
            String sku,
            String color,
            String size,
            Integer quantity
    ) {
    }

    record OrderEditSnapshot(
            String customerName,
            String phone,
            String shippingAddress,
            String deliveryTime,
            String priceNote,
            List<OrderItemSnapshot> items
    ) {
    }

    PageResponse<HitlFeedbackResponse> getFeedbacks(Boolean exportedOnly, String keyword, Pageable pageable);

    HitlFeedbackSummaryResponse getSummary();

    HitlFeedbackResponse recordFeedback(CreateHitlFeedbackRequest request);

    OrderEditSnapshot snapshotOrder(DraftOrder order);

    void captureDraftOrderCorrection(OrderEditSnapshot before, DraftOrder afterOrder);

    HitlFeedbackExportResponse exportDataset(ExportHitlDatasetRequest request);

    void deleteFeedback(String id);
}
