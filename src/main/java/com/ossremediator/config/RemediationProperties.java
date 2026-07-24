package com.ossremediator.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "oss-remediator")
public class RemediationProperties {
    private String buildTool = "maven";
    private String minimumSeverity = "HIGH";
    private int maxPlans = 5;
    private boolean dryRun = false;
    private boolean autoMerge = false;
    
    private AiConfig ai = new AiConfig();
    private ScannerConfig scanner = new ScannerConfig();
    private SearchConfig search = new SearchConfig();
    private GitHubConfig github = new GitHubConfig();  // ADD THIS
    
    @Data
    public static class AiConfig {
        private String provider = "gemini";
        private String openaiApiKey;
        private String openaiModel = "gpt-4";
        private String geminiApiKey;
        private String geminiModel = "gemini-2.0-flash";
        private String claudeApiKey;
        private String claudeModel = "claude-3-opus-20240229";
        private int maxTokens = 4000;
        private double temperature = 0.1;
    }
    
    @Data
    public static class ScannerConfig {
        private String osvUrl = "https://api.osv.dev/v1";
        private int batchSize = 100;
    }
    
    @Data
    public static class SearchConfig {
        private int maxStates = 10000;
        private int timeoutSeconds = 300;
    }
    
    // ADD THIS
    @Data
    public static class GitHubConfig {
        private String token;
        private String username;
        private String email = "oss-remediator@bot.com";
        private boolean createPR = true;
    }
}