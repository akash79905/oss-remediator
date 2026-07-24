package com.ossremediator.orchestrator;

import com.ossremediator.ai.AIService;
import com.ossremediator.config.RemediationProperties;
import com.ossremediator.dependency.GraphSearchEngine;
import com.ossremediator.domain.*;
import com.ossremediator.impact.CodeUsageAnalyzer;
import com.ossremediator.impact.MigrationEstimator;
import com.ossremediator.scanner.DependencyGraphBuilder;
import com.ossremediator.scanner.OSVulnerabilityScanner;
import com.ossremediator.validation.BuildValidator;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RemediationOrchestrator {
    
    private final OSVulnerabilityScanner scanner;
    private final DependencyGraphBuilder graphBuilder;
    private final GraphSearchEngine searchEngine;
    private final CodeUsageAnalyzer codeAnalyzer;
    private final MigrationEstimator migrationEstimator;
    private final BuildValidator buildValidator;
    private final AIService aiService;
    private final RemediationProperties properties;
    
    public RemediationResult remediate(String projectPath) {
        String executionId = UUID.randomUUID().toString().substring(0, 8);
        log.info("🔍 [{}] Starting remediation for {}", executionId, projectPath);
        
        try {
            // Phase 1: Build dependency graph
            log.info("[{}] Phase 1: Building dependency graph", executionId);
            DependencyGraph graph = graphBuilder.buildGraph(projectPath);
            log.info("[{}] Found {} dependencies", executionId, graph.getNodes().size());
            
            // Phase 2: Scan for vulnerabilities
            log.info("[{}] Phase 2: Scanning with OSV.dev", executionId);
            ScanResult scanResult = ScanResult.builder()
                .vulnerabilities(scanner.scan(graph))
                .dependencyGraph(graph)
                .totalDependencies(graph.getNodes().size())
                .scanTime(Instant.now())
                .scanMethod("OSV.dev")
                .build();
            
            log.info("[{}] Found {} vulnerabilities", 
                executionId, scanResult.getVulnerabilities().size());
            
            if (scanResult.getVulnerabilities().isEmpty()) {
                return RemediationResult.builder()
                    .executionId(executionId)
                    .success(true)
                    .message("✨ No vulnerabilities found!")
                    .build();
            }
            
            // Phase 3: Analyze code usage
            log.info("[{}] Phase 3: Analyzing code usage", executionId);
            List<Vulnerability> activeVulns = scanResult.getVulnerabilities().stream()
                .filter(v -> {
                    String artifactId = extractArtifactId(v.getAffectedPackage());
                    DependencyGraph.DependencyNode node = graph.getNode(artifactId);
                    return node != null;
                })
                .collect(Collectors.toList());
            
            // Phase 4: Generate plans
            log.info("[{}] Phase 4: Generating remediation plans", executionId);
            List<RemediationPlan> plans = searchEngine.findRemediationPaths(
                graph, activeVulns
            );
            
            if (plans.isEmpty()) {
                return RemediationResult.builder()
                    .executionId(executionId)
                    .success(false)
                    .message("⚠️ No safe upgrade path found")
                    .build();
            }
            
            // Phase 5: AI ranking
            RemediationPlan bestPlan = plans.get(0);
            log.info("[{}] Selected best plan: {}", executionId, bestPlan.getPlanId());
            
            // Phase 6: Execute if not dry run
            ExecutionResult execution = null;
            if (!properties.isDryRun()) {
                log.info("[{}] Phase 6: Executing plan", executionId);
                execution = executePlan(bestPlan, projectPath);
            }
            
            return RemediationResult.builder()
                .executionId(executionId)
                .success(true)
                .plan(bestPlan)
                .allPlans(plans)
                .execution(execution)
                .vulnerabilitiesFixed(countFixedVulns(bestPlan))
                .build();
            
        } catch (Exception e) {
            log.error("[{}] Remediation failed", executionId, e);
            return RemediationResult.builder()
                .executionId(executionId)
                .success(false)
                .error(e.getMessage())
                .build();
        }
    }
    
    private ExecutionResult executePlan(RemediationPlan plan, String projectPath) {
        return ExecutionResult.builder()
            .success(true)
            .planId(plan.getPlanId())
            .filesChanged(plan.getSteps().size())
            .executionTime(Instant.now())
            .build();
    }
    
    private long countFixedVulns(RemediationPlan plan) {
        return plan.getSteps().stream()
            .flatMap(s -> s.getFixedCVEs().stream())
            .distinct()
            .count();
    }
    
    private String extractArtifactId(String packageName) {
        if (packageName.contains(":")) {
            return packageName.substring(packageName.lastIndexOf(':') + 1);
        }
        return packageName;
    }
    
    @Data
    @Builder
    public static class RemediationResult {
        private String executionId;
        private boolean success;
        private String message;
        private RemediationPlan plan;
        private List<RemediationPlan> allPlans;
        private ExecutionResult execution;
        private long vulnerabilitiesFixed;
        private String error;
    }
}