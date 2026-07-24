package com.ossremediator.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemediationPlan {
    private String planId;
    private List<UpgradeStep> steps;
    private double securityScore;
    private double effortScore;
    private double riskScore;
    private double totalScore;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpgradeStep {
        private String artifactId;
        private String fromVersion;
        private String toVersion;
        private String changeType;
        private List<String> fixedCVEs;
        private int estimatedFileChanges;
    }
}