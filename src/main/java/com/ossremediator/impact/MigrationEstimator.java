package com.ossremediator.impact;

import com.ossremediator.ai.AIService;
import com.ossremediator.domain.RemediationPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MigrationEstimator {
    
    private final AIService aiService;
    
    public MigrationEstimate estimate(RemediationPlan.UpgradeStep step) {
        String prompt = String.format("""
            Estimate the migration effort for upgrading:
            Package: %s
            From: %s
            To: %s
            
            Output ONLY one word: LOW, MEDIUM, or HIGH
            """,
            step.getArtifactId(),
            step.getFromVersion(),
            step.getToVersion()
        );
        
        try {
            String response = aiService.complete(prompt).trim().toUpperCase();
            
            return switch (response) {
                case "LOW" -> new MigrationEstimate(EffortLevel.LOW, 1, 5);
                case "HIGH" -> new MigrationEstimate(EffortLevel.HIGH, 20, 50);
                default -> new MigrationEstimate(EffortLevel.MEDIUM, 5, 20);
            };
        } catch (Exception e) {
            log.warn("AI estimation failed, using default MEDIUM", e);
            return new MigrationEstimate(EffortLevel.MEDIUM, 5, 20);
        }
    }
    
    public enum EffortLevel { LOW, MEDIUM, HIGH }
    
    public record MigrationEstimate(
        EffortLevel level,
        int minFilesToChange,
        int maxFilesToChange
    ) {
        public int getEstimatedChanges() {
            return (minFilesToChange + maxFilesToChange) / 2;
        }
    }
}