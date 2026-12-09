package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.SuggestQuestionRequest;
import com.example.voie.entity.dto.response.LlmPreprocessResponse;
import com.example.voie.entity.dto.response.LlmStatusResponse;
import com.example.voie.entity.dto.response.SuggestQuestionResponse;
import com.example.voie.service.LlmAssistantService;
import org.springframework.stereotype.Service;

@Service
public class LlmAssistantServiceImpl implements LlmAssistantService {

    @Override
    public LlmStatusResponse getStatus() {
        return LlmStatusResponse.builder()
                .geminiConfigured(false)
                .openaiConfigured(false)
                .offlineFallbackAvailable(true)
                .build();
    }

    @Override
    public LlmPreprocessResponse normalizeMixedSlang(String text, LlmOptionsRequest options) {
        // TODO: Triển khai chuẩn hóa teencode/slang qua Gemini/OpenAI hoặc rule fallback
        return LlmPreprocessResponse.builder()
                .originalText(text)
                .normalizedText(text)
                .changed(false)
                .providerUsed("skeleton")
                .note("Module LLM Assistant đang ở trạng thái skeleton.")
                .build();
    }

    @Override
    public SuggestQuestionResponse suggestCustomerQuestion(SuggestQuestionRequest request) {
        // TODO: Triển khai sinh câu hỏi CSKH cho trường thiếu/mơ hồ
        return SuggestQuestionResponse.builder()
                .field(request.getField())
                .status(request.getStatus())
                .question("")
                .providerUsed("skeleton")
                .build();
    }

    @Override
    public CommentReplyGenerationResult generatePostCommentReply(CommentReplyContext context, LlmOptionsRequest options) {
        // TODO: Triển khai sinh câu trả lời tự động cho bình luận khách hàng
        return new CommentReplyGenerationResult("", "skeleton", null);
    }
}
