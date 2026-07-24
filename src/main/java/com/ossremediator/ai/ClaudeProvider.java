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
@ConditionalOnProperty(name = "oss-remediator.ai.provider", havingValue = "claude")
public class ClaudeProvider implements AIProvider {
    
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final RemediationProperties properties;
    
    private static final MediaType JSON = MediaType.parse("application/json");
    
    @Override
    public String getProviderName() {
        return "Claude";
    }
    
    @Override
    public boolean isAvailable() {
        return properties.getAi().getClaudeApiKey() != null;
    }
    
    @Override
    public String complete(String prompt) {
        try {
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", properties.getAi().getClaudeModel());
            requestBody.put("max_tokens", properties.getAi().getMaxTokens());
            requestBody.put("messages", List.of(
                Map.of("role", "user", "content", prompt)
            ));
            
            String json = objectMapper.writeValueAsString(requestBody);
            
            Request request = new Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .header("x-api-key", properties.getAi().getClaudeApiKey())
                .header("anthropic-version", "2023-06-01")
                .post(RequestBody.create(json, JSON))
                .build();
            
            try (Response response = httpClient.newCall(request).execute()) {
                String responseBody = response.body().string();
                return parseResponse(responseBody);
            }
            
        } catch (IOException e) {
            log.error("Claude API call failed", e);
            throw new RuntimeException("Claude API failed", e);
        }
    }
    
    private String parseResponse(String json) {
        try {
            Map<String, Object> response = objectMapper.readValue(json, Map.class);
            List<Map<String, Object>> content = (List<Map<String, Object>>) response.get("content");
            
            if (content != null && !content.isEmpty()) {
                return (String) content.get(0).get("text");
            }
        } catch (Exception e) {
            log.error("Failed to parse Claude response", e);
        }
        
        return "MEDIUM";
    }
}