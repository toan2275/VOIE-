package com.example.voie.service.impl;

import com.example.voie.service.LlmProviderClient;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class HttpLlmProviderClient implements LlmProviderClient {

    private final WebClient.Builder webClientBuilder;

    @Value("${app.gemini.base-url:https://generativelanguage.googleapis.com/v1beta/models/}")
    private String geminiBaseUrl;

    @Value("${app.gemini.timeout-ms:15000}")
    private int geminiTimeoutMs;

    @Value("${app.openai.base-url:https://api.openai.com/v1}")
    private String openaiBaseUrl;

    @Value("${app.openai.timeout-ms:15000}")
    private int openaiTimeoutMs;

    @Override
    public String generateCompletion(
            String provider,
            String apiKey,
            String model,
            String systemPrompt,
            String userPrompt) {
        if ("gemini".equalsIgnoreCase(provider)) {
            return callGemini(apiKey, model, systemPrompt, userPrompt);
        }
        if ("openai".equalsIgnoreCase(provider)) {
            return callOpenAi(apiKey, model, systemPrompt, userPrompt);
        }
        throw new LlmProviderException("Nhà cung cấp LLM không được hỗ trợ: " + provider);
    }

    private String callGemini(String apiKey, String model, String systemPrompt, String userPrompt) {
        String base = geminiBaseUrl.endsWith("/") ? geminiBaseUrl : geminiBaseUrl + "/";
        String url = base + model + ":generateContent";

        Map<String, Object> payload = Map.of(
                "systemInstruction", Map.of(
                        "parts", List.of(Map.of("text", systemPrompt))
                ),
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", userPrompt))
                        )
                ),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "maxOutputTokens", 512
                )
        );

        try {
            JsonNode response = webClientBuilder.build()
                    .post()
                    .uri(url)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofMillis(Math.max(geminiTimeoutMs, 1000)));

            String text = extractGeminiText(response);
            if (text == null || text.isBlank()) {
                throw new LlmProviderException("Gemini trả về phản hồi rỗng.");
            }
            return text.trim();
        } catch (LlmProviderException ex) {
            throw ex;
        } catch (WebClientResponseException ex) {
            log.warn("Gemini HTTP {} error: {}", ex.getStatusCode().value(), ex.getResponseBodyAsString());
            throw new LlmProviderException("Gemini API trả lỗi HTTP " + ex.getStatusCode().value(), ex);
        } catch (Exception ex) {
            log.warn("Gemini call failed: {}", ex.getMessage());
            throw new LlmProviderException("Không thể kết nối Gemini: " + ex.getMessage(), ex);
        }
    }

    private String callOpenAi(String apiKey, String model, String systemPrompt, String userPrompt) {
        String base = openaiBaseUrl.endsWith("/") ? openaiBaseUrl.substring(0, openaiBaseUrl.length() - 1) : openaiBaseUrl;
        String url = base + "/chat/completions";

        Map<String, Object> payload = Map.of(
                "model", model,
                "temperature", 0.2,
                "max_tokens", 512,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        try {
            JsonNode response = webClientBuilder.build()
                    .post()
                    .uri(url)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofMillis(Math.max(openaiTimeoutMs, 1000)));

            String text = extractOpenAiText(response);
            if (text == null || text.isBlank()) {
                throw new LlmProviderException("OpenAI trả về phản hồi rỗng.");
            }
            return text.trim();
        } catch (LlmProviderException ex) {
            throw ex;
        } catch (WebClientResponseException ex) {
            log.warn("OpenAI HTTP {} error: {}", ex.getStatusCode().value(), ex.getResponseBodyAsString());
            throw new LlmProviderException("OpenAI API trả lỗi HTTP " + ex.getStatusCode().value(), ex);
        } catch (Exception ex) {
            log.warn("OpenAI call failed: {}", ex.getMessage());
            throw new LlmProviderException("Không thể kết nối OpenAI: " + ex.getMessage(), ex);
        }
    }

    private String extractGeminiText(JsonNode root) {
        if (root == null) {
            return null;
        }
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            return null;
        }
        JsonNode parts = candidates.get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (JsonNode part : parts) {
            String t = part.path("text").asText("");
            if (!t.isBlank()) {
                if (!sb.isEmpty()) {
                    sb.append('\n');
                }
                sb.append(t);
            }
        }
        return sb.toString();
    }

    private String extractOpenAiText(JsonNode root) {
        if (root == null) {
            return null;
        }
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            return null;
        }
        return choices.get(0).path("message").path("content").asText(null);
    }
}
