package com.ossremediator.api;

import com.ossremediator.orchestrator.RemediationOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/webhook")
@RequiredArgsConstructor
public class WebhookController {
    
    private final RemediationOrchestrator orchestrator;
    
    @PostMapping("/github")
    public String handleGitHubWebhook(@RequestBody Map<String, Object> payload) {
        log.info("Received GitHub webhook");
        
        String action = (String) payload.get("action");
        if ("opened".equals(action) || "synchronize".equals(action)) {
            Map<String, Object> repository = (Map<String, Object>) payload.get("repository");
            String repoName = (String) repository.get("full_name");
            
            log.info("Triggering remediation for: {}", repoName);
            // Async remediation would go here
        }
        
        return "OK";
    }
}