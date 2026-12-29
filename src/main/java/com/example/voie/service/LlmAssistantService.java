package com.example.voie.service;

import com.example.voie.entity.dto.request.AssistConversationRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.SuggestQuestionRequest;
import com.example.voie.entity.dto.response.ConversationAiAssistResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.LlmPreprocessResponse;
import com.example.voie.entity.dto.response.LlmStatusResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.dto.response.SuggestQuestionResponse;
import com.example.voie.entity.enums.CommentIntent;

import java.util.List;
import java.util.Map;

public interface LlmAssistantService {

    record CommentReplyContext(
            String postTitle,
            String postContent,
            Integer postPriceVnd,
            String productSku,
            String productName,
            String authorName,
            String rawCommentText,
            String normalizedCommentText,
            CommentIntent intent,
            Map<String, FieldResultResponse> fields,
            List<String> missingOrAmbiguousFields,
            String draftOrderCode,
            List<String> availableColors,
            List<String> availableSizes,
            String unavailableVariantReason,
            List<String> availableVariants,
            String existingOrderCode,
            String existingOrderStatus,
            String existingOrderSummary,
            List<String> alternativeProductSuggestions
    ) {
        public CommentReplyContext(
                String postTitle,
                String postContent,
                Integer postPriceVnd,
                String productSku,
                String productName,
                String authorName,
                String rawCommentText,
                String normalizedCommentText,
                CommentIntent intent,
                Map<String, FieldResultResponse> fields,
                List<String> missingOrAmbiguousFields,
                String draftOrderCode,
                List<String> availableColors,
                List<String> availableSizes) {
            this(postTitle, postContent, postPriceVnd, productSku, productName, authorName,
                    rawCommentText, normalizedCommentText, intent, fields, missingOrAmbiguousFields,
                    draftOrderCode, availableColors, availableSizes, null, List.of(),
                    null, null, null, List.of());
        }

        public CommentReplyContext(
                String postTitle,
                String postContent,
                Integer postPriceVnd,
                String productSku,
                String productName,
                String authorName,
                String rawCommentText,
                String normalizedCommentText,
                CommentIntent intent,
                Map<String, FieldResultResponse> fields,
                List<String> missingOrAmbiguousFields,
                String draftOrderCode,
                List<String> availableColors,
                List<String> availableSizes,
                String unavailableVariantReason,
                List<String> availableVariants) {
            this(postTitle, postContent, postPriceVnd, productSku, productName, authorName,
                    rawCommentText, normalizedCommentText, intent, fields, missingOrAmbiguousFields,
                    draftOrderCode, availableColors, availableSizes, unavailableVariantReason, availableVariants,
                    null, null, null, List.of());
        }
    }

    record CommentReplyGenerationResult(
            String replyText,
            String providerUsed,
            String fallbackReason
    ) {
    }

    LlmStatusResponse getStatus();

    LlmPreprocessResponse normalizeMixedSlang(String text, LlmOptionsRequest options);

    LlmPreprocessResponse normalizeMixedSlang(String text, Boolean useLlm, LlmOptionsRequest options);

    SuggestQuestionResponse suggestCustomerQuestion(SuggestQuestionRequest request);

    ConversationAiAssistResponse assistConversation(
            AssistConversationRequest request,
            MultiTurnExtractResponse m3Extraction
    );

    CommentReplyGenerationResult generatePostCommentReply(CommentReplyContext context, LlmOptionsRequest options);
}
