package com.ossremediator.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ossremediator.config.RemediationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "oss-remediator.ai.provider", havingValue = "gemini")
public class GeminiProvider implements AIProvider {

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final RemediationProperties properties;

    private static final MediaType JSON = MediaType.parse("application/json");
    private static final String API_URL = "https://generativelanguage.googleapis.com/v1/models/%s:generateContent?key=%s";

    @Override
    public String getProviderName() {
        return "Gemini";
    }

    @Override
    public boolean isAvailable() {
        String apiKey = properties.getAi().getGeminiApiKey();
        return apiKey != null && !apiKey.isEmpty() && !apiKey.startsWith("your-");
    }

    @Override
    public String complete(String prompt) {
        if (!isAvailable()) {
            log.warn("Gemini API key not configured, returning default response");
            return "MEDIUM";
        }

        try {
            String model = properties.getAi().getGeminiModel();
            String apiKey = properties.getAi().getGeminiApiKey();
            String url = String.format(API_URL, model, apiKey);

            // Build Gemini request body
            Map<String, Object> requestBody = new HashMap<>();
            
            // System instruction
            Map<String, Object> systemInstruction = new HashMap<>();
            Map<String, String> parts = new HashMap<>();
            parts.put("text", "You are a security remediation expert. Respond concisely with only the requested information.");
            systemInstruction.put("parts", List.of(parts));
            requestBody.put("system_instruction", systemInstruction);
            
            // User content
            Map<String, Object> content = new HashMap<>();
            content.put("role", "user");
            
            Map<String, String> userPart = new HashMap<>();
            userPart.put("text", prompt);
            content.put("parts", List.of(userPart));
            
            requestBody.put("contents", List.of(content));
            
            // Generation config
            Map<String, Object> generationConfig = new HashMap<>();
            generationConfig.put("temperature", properties.getAi().getTemperature());
            generationConfig.put("maxOutputTokens", properties.getAi().getMaxTokens());
            generationConfig.put("topP", 0.95);
            generationConfig.put("topK", 40);
            requestBody.put("generationConfig", generationConfig);

            String json = objectMapper.writeValueAsString(requestBody);
            
            log.debug("Calling Gemini API with model: {}", model);

            Request request = new Request.Builder()
                .url(url)
                .post(RequestBody.create(json, JSON))
                .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "No error body";
                    log.error("Gemini API returned status {}: {}", response.code(), errorBody);
                    
                    // Handle rate limiting (429)
                    if (response.code() == 429) {
                        log.warn("Gemini rate limit hit, waiting before retry...");
                        Thread.sleep(2000); // Wait 2 seconds
                        return complete(prompt); // Retry once
                    }
                    
                    return "MEDIUM";
                }
                
                String responseBody = response.body().string();
                log.debug("Gemini response received");
                return parseResponse(responseBody);
            }

        } catch (IOException | InterruptedException e) {
            log.error("Gemini API call failed: {}", e.getMessage());
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return "MEDIUM";
        }
    }

    private String parseResponse(String json) {
        try {
            Map<String, Object> response = objectMapper.readValue(json, Map.class);
            List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");

            if (candidates != null && !candidates.isEmpty()) {
                Map<String, Object> candidate = candidates.get(0);
                Map<String, Object> content = (Map<String, Object>) candidate.get("content");
                List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");

                if (parts != null && !parts.isEmpty()) {
                    String text = (String) parts.get(0).get("text");
                    return text != null ? text.trim() : "MEDIUM";
                }
            }
            
            // Check for prompt feedback (safety filters)
            if (response.containsKey("promptFeedback")) {
                Map<String, Object> promptFeedback = (Map<String, Object>) response.get("promptFeedback");
                if (promptFeedback.containsKey("blockReason")) {
                    log.warn("Gemini response blocked: {}", promptFeedback.get("blockReason"));
                }
            }
            
        } catch (Exception e) {
            log.error("Failed to parse Gemini response: {}", e.getMessage());
        }

        return "MEDIUM";
    }
}