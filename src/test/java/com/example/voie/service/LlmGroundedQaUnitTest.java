package com.example.voie.service;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Category;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.request.AssistConversationRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.TurnInputRequest;
import com.example.voie.entity.dto.response.ConversationAiAssistResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.LineOrderItemResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.mapper.CatalogMapper;
import com.example.voie.nlp.CatalogVariantResolver;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.CategoryRepository;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.impl.LlmAssistantServiceImpl;
import com.example.voie.utils.VietnameseTextNormalizer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LlmGroundedQaUnitTest {

    private LlmProviderClient llmProviderClient;
    private ProductRepository productRepository;
    private CatalogColorRepository colorRepository;
    private CatalogSizeRepository sizeRepository;
    private ProductVariantRepository variantRepository;
    private LlmAssistantServiceImpl service;

    @BeforeEach
    void setUp() {
        llmProviderClient = mock(LlmProviderClient.class);
        RedisService redisService = mock(RedisService.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        productRepository = mock(ProductRepository.class);
        colorRepository = mock(CatalogColorRepository.class);
        sizeRepository = mock(CatalogSizeRepository.class);
        variantRepository = mock(ProductVariantRepository.class);
        DraftOrderRepository draftOrderRepository = mock(DraftOrderRepository.class);

        CatalogMapper catalogMapper = new CatalogMapper(new ObjectMapper());
        CatalogVariantResolver variantResolver = new CatalogVariantResolver(
                variantRepository, colorRepository, sizeRepository, catalogMapper
        );
        service = new LlmAssistantServiceImpl(
                new VietnameseTextNormalizer(),
                llmProviderClient,
                redisService,
                categoryRepository,
                productRepository,
                colorRepository,
                sizeRepository,
                variantRepository,
                draftOrderRepository,
                catalogMapper,
                variantResolver
        );
        ReflectionTestUtils.setField(service, "geminiApiKey", "test-gemini-key");
        ReflectionTestUtils.setField(service, "geminiModel", "gemini-3.5-flash-lite");

        CatalogColor black = CatalogColor.builder().code("BLACK").name("Đen").ambiguous(false).aliasesJson("[\"đen\",\"den\"]").build();
        CatalogColor white = CatalogColor.builder().code("WHITE").name("Trắng").ambiguous(false).aliasesJson("[\"trắng\",\"trang\"]").build();
        CatalogSize sizeM = CatalogSize.builder().code("M").ambiguous(false).aliasesJson("[\"m\"]").build();
        CatalogSize sizeL = CatalogSize.builder().code("L").ambiguous(false).aliasesJson("[\"l\"]").build();
        when(colorRepository.findAllByOrderByCodeAsc()).thenReturn(List.of(black, white));
        when(sizeRepository.findAllByOrderByCodeAsc()).thenReturn(List.of(sizeM, sizeL));

        Category cat = Category.builder().id("cat-1").categoryCode("AT").categoryName("Áo thun").build();
        Product p = Product.builder().id("prod-1").sku("AT-01").name("Áo thun cổ tròn basic").category(cat).active(true).aliasesJson("[\"áo thun\"]").build();
        ProductVariant vBlackL = ProductVariant.builder()
                .id("var-1").product(p).variantSku("AT-01-BLACK-L")
                .colorCode("BLACK").sizeCode("L").priceVnd(159000).stockQuantity(35).active(true).build();

        when(productRepository.findAllActiveWithCategory()).thenReturn(List.of(p));
        when(productRepository.findBySkuWithCategory("AT-01")).thenReturn(Optional.of(p));
        when(variantRepository.findByProduct_IdOrderByVariantSkuAsc("prod-1")).thenReturn(List.of(vBlackL));
    }

    @Test
    @DisplayName("Cách 2: assistConversation passes latest customer question, post content & real variant stock into grounded LLM prompt")
    void assistConversationSendsGroundedContextToLlm() {
        when(llmProviderClient.generateCompletion(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn("Dạ chào chị An, mẫu Áo thun AT-01 chất Cotton 100% thấm hút tốt, màu Đen size L hiện còn 35 chiếc giá 159.000đ ạ. Chị cho em xin SĐT và địa chỉ để lên đơn nhé ạ!");

        MultiTurnExtractResponse m3 = MultiTurnExtractResponse.builder()
                .orderStatus("NEED_INFO")
                .outOfStock(false)
                .fields(Map.of(
                        "ITEM", FieldResultResponse.builder().status(FieldStatus.FOUND).value("Áo thun cổ tròn basic").normalizedValue("AT-01").build(),
                        "ATTR_COLOR", FieldResultResponse.builder().status(FieldStatus.FOUND).value("Đen").normalizedValue("BLACK").build(),
                        "ATTR_SIZE", FieldResultResponse.builder().status(FieldStatus.FOUND).value("L").normalizedValue("L").build()
                ))
                .lineItems(List.of(LineOrderItemResponse.builder()
                        .lineNo(1).sku("AT-01").item("Áo thun cổ tròn basic")
                        .attrColor("Đen").attrSize("L").unitPriceVnd(159000).outOfStock(false).build()))
                .build();

        AssistConversationRequest req = AssistConversationRequest.builder()
                .customerName("Chị An")
                .useLlm(true)
                .llm(LlmOptionsRequest.builder().provider("gemini").build())
                .postTitle("Áo thun basic AT-01")
                .postContent("Chất vải Cotton 100% thoáng mát. Freeship từ 2 áo.")
                .postPriceVnd(159000)
                .turns(List.of(
                        TurnInputRequest.builder().id("t1").sender("CUSTOMER").text("Cho mình xem áo thun đen size L").build(),
                        TurnInputRequest.builder().id("t2").sender("CUSTOMER").text("Chất vải gì với còn hàng màu đen L không shop?").build()
                ))
                .build();

        ConversationAiAssistResponse resp = service.assistConversation(req, m3);

        assertThat(resp.getProviderUsed()).isEqualTo("gemini");
        assertThat(resp.getSuggestedReply()).contains("Cotton 100%", "159.000đ");

        ArgumentCaptor<String> systemPromptCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userPromptCaptor = ArgumentCaptor.forClass(String.class);
        verify(llmProviderClient).generateCompletion(
                org.mockito.ArgumentMatchers.eq("gemini"),
                anyString(),
                anyString(),
                systemPromptCaptor.capture(),
                userPromptCaptor.capture()
        );

        assertThat(systemPromptCaptor.getValue()).contains("ĐÚNG TRỌNG TÂM");
        assertThat(userPromptCaptor.getValue())
                .contains("[CÂU HỎI / TIN NHẮN MỚI NHẤT CỦA KHÁCH]")
                .contains("Chất vải gì với còn hàng màu đen L không shop?")
                .contains("Chất vải Cotton 100% thoáng mát")
                .contains("BLACK L (giá 159.000đ, còn 35)");
    }

    @Test
    @DisplayName("Cách 2: Anti-Hallucination Guard rejects invented phone numbers and falls back to offline grounded answer")
    void assistConversationRejectsHallucinatedPhoneInLlmReply() {
        when(llmProviderClient.generateCompletion(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn("Dạ còn hàng ạ, chị gọi hotline 0999888777 giúp shop nhé!");

        MultiTurnExtractResponse m3 = MultiTurnExtractResponse.builder()
                .orderStatus("NEED_INFO")
                .outOfStock(false)
                .fields(Map.of(
                        "ITEM", FieldResultResponse.builder().status(FieldStatus.FOUND).value("Áo thun cổ tròn basic").normalizedValue("AT-01").build()
                ))
                .lineItems(List.of(LineOrderItemResponse.builder()
                        .lineNo(1).sku("AT-01").item("Áo thun cổ tròn basic").unitPriceVnd(159000).outOfStock(false).build()))
                .build();

        AssistConversationRequest req = AssistConversationRequest.builder()
                .customerName("Lan")
                .useLlm(true)
                .llm(LlmOptionsRequest.builder().provider("gemini").build())
                .turns(List.of(TurnInputRequest.builder().id("t1").sender("CUSTOMER").text("Áo thun này giá bao nhiêu shop?").build()))
                .build();

        ConversationAiAssistResponse resp = service.assistConversation(req, m3);

        assertThat(resp.getProviderUsed()).isEqualTo("offline_fallback");
        assertThat(resp.getSuggestedReply()).contains("159.000đ").doesNotContain("0999888777");
    }

    @Test
    @DisplayName("Cách 2: generatePostCommentReply grounds LLM with raw customer comment & post content")
    void generatePostCommentReplySendsGroundedPrompt() {
        when(llmProviderClient.generateCompletion(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn("Dạ chào anh Bảo, 1m72 65kg anh mặc size L là vừa đẹp ạ, chất Cotton 100% mát nhẹ, giá 159.000đ ạ!");

        LlmAssistantService.CommentReplyContext ctx = new LlmAssistantService.CommentReplyContext(
                "Áo thun basic AT-01",
                "Chất vải Cotton 100% mát nhẹ. Freeship từ 2 áo.",
                159000,
                "AT-01",
                "Áo thun cổ tròn basic",
                "Bảo",
                "1m72 65kg mặc size gì, vải có mát không shop?",
                "1m72 65kg mặc size gì, vải có mát không shop?",
                CommentIntent.PRODUCT_INQUIRY,
                Map.of(),
                List.of("màu áo", "SĐT"),
                null,
                List.of("Đen", "Trắng"),
                List.of("M", "L"),
                null,
                List.of()
        );

        LlmAssistantService.CommentReplyGenerationResult res = service.generatePostCommentReply(
                ctx,
                LlmOptionsRequest.builder().provider("gemini").build()
        );

        assertThat(res.providerUsed()).isEqualTo("gemini");
        assertThat(res.replyText()).contains("size L");

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(llmProviderClient).generateCompletion(anyString(), anyString(), anyString(), anyString(), promptCaptor.capture());
        assertThat(promptCaptor.getValue())
                .contains("[BÌNH LUẬN MỚI CỦA KHÁCH]")
                .contains("1m72 65kg mặc size gì, vải có mát không shop?")
                .contains("Chất vải Cotton 100% mát nhẹ");
    }
}
