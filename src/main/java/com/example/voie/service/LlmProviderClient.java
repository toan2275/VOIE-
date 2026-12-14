package com.example.voie.service;

public interface LlmProviderClient {

    String generateCompletion(
            String provider,
            String apiKey,
            String model,
            String systemPrompt,
            String userPrompt
    );

    class LlmProviderException extends RuntimeException {
        public LlmProviderException(String message) {
            super(message);
        }

        public LlmProviderException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
