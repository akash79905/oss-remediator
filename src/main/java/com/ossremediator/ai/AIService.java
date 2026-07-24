package com.ossremediator.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class AIService {

    private final AIProvider primaryProvider;
    private final List<AIProvider> fallbackProviders;
    
    // Simple cache to avoid repeated API calls
    private final Map<String, String> responseCache = new ConcurrentHashMap<>();
    private static final int MAX_CACHE_SIZE = 100;

    public AIService(List<AIProvider> providers) {
        this.fallbackProviders = new ArrayList<>();
        
        AIProvider primary = null;
        
        // Log available providers
        log.info("Available AI providers:");
        for (AIProvider provider : providers) {
            log.info("  - {} (available: {})", provider.getProviderName(), provider.isAvailable());
            
            if (provider.isAvailable() && primary == null) {
                primary = provider;
            } else if (provider != primary) {
                fallbackProviders.add(provider);
            }
        }
        
        this.primaryProvider = primary != null ? primary : new FallbackProvider();
        log.info("✅ Primary AI: {}", this.primaryProvider.getProviderName());
        log.info("🔄 Fallbacks: {}", fallbackProviders.size());
    }

    /**
     * Complete a prompt using the best available AI provider
     */
    public String complete(String prompt) {
        // Check cache first for identical prompts
        String cacheKey = prompt.substring(0, Math.min(prompt.length(), 100));
        String cached = responseCache.get(cacheKey);
        if (cached != null) {
            log.debug("Using cached AI response");
            return cached;
        }

        // Try primary provider
        try {
            log.debug("Calling primary provider: {}", primaryProvider.getProviderName());
            String response = primaryProvider.complete(prompt);
            cacheResponse(cacheKey, response);
            return response;
        } catch (Exception e) {
            log.warn("❌ Primary AI provider failed: {}", e.getMessage());
        }

        // Try fallback providers
        for (AIProvider fallback : fallbackProviders) {
            try {
                if (fallback.isAvailable()) {
                    log.info("🔄 Using fallback: {}", fallback.getProviderName());
                    String response = fallback.complete(prompt);
                    cacheResponse(cacheKey, response);
                    return response;
                }
            } catch (Exception e) {
                log.warn("❌ Fallback {} failed: {}", fallback.getProviderName(), e.getMessage());
            }
        }

        log.warn("⚠️ All AI providers failed, returning default response");
        return "MEDIUM";
    }

    /**
     * Estimate migration effort for a package upgrade
     */
    public String estimateMigrationEffort(String packageName, String fromVersion, String toVersion) {
        String prompt = String.format("""
            Estimate the migration effort for upgrading %s from version %s to %s.
            Consider: API changes, deprecated features, breaking changes, typical migration complexity.
            Respond with ONLY ONE WORD: LOW, MEDIUM, or HIGH.
            """, packageName, fromVersion, toVersion);
        
        String response = complete(prompt).trim().toUpperCase();
        
        // Validate response
        if (response.contains("LOW")) return "LOW";
        if (response.contains("HIGH")) return "HIGH";
        return "MEDIUM";
    }

    /**
     * Rank remediation plans using AI
     */
    public String rankPlans(String plansDescription) {
        String prompt = String.format("""
            You are evaluating dependency upgrade plans for a Java project.
            Rank the following plans from best to worst considering:
            1. Security improvement (more critical/high CVEs fixed is better)
            2. Stability risk (fewer major version changes is better)
            3. Migration effort (fewer files to change is better)
            
            Plans:
            %s
            
            Output ONLY the plan IDs in order of preference, separated by commas.
            Example: PLAN-001,PLAN-003,PLAN-002
            """, plansDescription);
        
        return complete(prompt);
    }

    private String loadTemplate(String templateName) {
        try {
            var resource = getClass().getResourceAsStream("/prompts/" + templateName + ".txt");
            if (resource != null) {
                return new String(resource.readAllBytes());
            }
        } catch (Exception e) {
            log.debug("Could not load template: {}", templateName);
        }
        return null;
    }

    private void cacheResponse(String key, String response) {
        if (responseCache.size() >= MAX_CACHE_SIZE) {
            String firstKey = responseCache.keySet().iterator().next();
            responseCache.remove(firstKey);
        }
        responseCache.put(key, response);
    }

    /**
     * Fallback provider when no AI is configured
     */
    private static class FallbackProvider implements AIProvider {
        @Override
        public String getProviderName() {
            return "Fallback (No AI configured)";
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public String complete(String prompt) {
            // Intelligent fallback based on prompt content
            if (prompt.contains("LOW") || prompt.contains("MEDIUM") || prompt.contains("HIGH")) {
                return "MEDIUM"; // Default effort estimate
            }
            return "PLAN-001"; // Default plan ranking
        }
    }
}