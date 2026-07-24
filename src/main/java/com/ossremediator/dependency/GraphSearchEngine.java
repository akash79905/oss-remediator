package com.ossremediator.dependency;

import com.ossremediator.config.RemediationProperties;
import com.ossremediator.domain.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class GraphSearchEngine {
    
    private final CostCalculator costCalculator;
    private final RemediationProperties properties;
    
    public List<RemediationPlan> findRemediationPaths(
            DependencyGraph graph,
            List<Vulnerability> activeVulnerabilities) {
        
        List<RemediationPlan> plans = new ArrayList<>();
        PriorityQueue<SearchState> queue = new PriorityQueue<>();
        
        queue.add(new SearchState(graph, new ArrayList<>(), 0));
        int statesExplored = 0;
        int maxStates = properties.getSearch().getMaxStates();
        
        while (!queue.isEmpty() && statesExplored < maxStates) {
            SearchState current = queue.poll();
            statesExplored++;
            
            // Check if all vulns are fixed
            if (allVulnerabilitiesFixed(current.graph, activeVulnerabilities)) {
                RemediationPlan plan = createPlan(current, activeVulnerabilities);
                plans.add(plan);
                
                if (plans.size() >= properties.getMaxPlans()) {
                    break;
                }
                continue;
            }
            
            // Generate next states
            List<Vulnerability> unfixed = getUnfixedVulnerabilities(
                current.graph, activeVulnerabilities
            );
            
            for (Vulnerability vuln : unfixed) {
                List<String> fixVersions = vuln.getFixedVersions();
                if (fixVersions == null || fixVersions.isEmpty()) {
                    continue;
                }
                
                for (String fixVersion : fixVersions) {
                    DependencyGraph newGraph = applyUpgrade(
                        current.graph, vuln.getAffectedPackage(), fixVersion
                    );
                    
                    if (newGraph != null) {
                        double newCost = costCalculator.calculateCost(newGraph, activeVulnerabilities);
                        
                        List<RemediationPlan.UpgradeStep> newSteps = 
                            new ArrayList<>(current.steps);
                        
                        newSteps.add(RemediationPlan.UpgradeStep.builder()
                            .artifactId(vuln.getAffectedPackage())
                            .fromVersion(vuln.getCurrentVersion())
                            .toVersion(fixVersion)
                            .fixedCVEs(List.of(vuln.getCveId()))
                            .build());
                        
                        queue.add(new SearchState(newGraph, newSteps, newCost));
                    }
                }
            }
            
            // Keep queue manageable
            while (queue.size() > 200) {
                queue.poll();
            }
        }
        
        log.info("Explored {} states, found {} plans", statesExplored, plans.size());
        
        return plans.stream()
            .map(plan -> scorePlan(plan, activeVulnerabilities))
            .sorted(Comparator.comparingDouble(RemediationPlan::getTotalScore).reversed())
            .collect(Collectors.toList());
    }
    
    private boolean allVulnerabilitiesFixed(DependencyGraph graph, 
                                           List<Vulnerability> vulnerabilities) {
        return getUnfixedVulnerabilities(graph, vulnerabilities).isEmpty();
    }
    
    private List<Vulnerability> getUnfixedVulnerabilities(
            DependencyGraph graph, List<Vulnerability> vulnerabilities) {
        
        return vulnerabilities.stream()
            .filter(v -> {
                String artifactId = extractArtifactId(v.getAffectedPackage());
                DependencyGraph.DependencyNode node = graph.getNode(artifactId);
                return node != null && node.getVersion().equals(v.getCurrentVersion());
            })
            .collect(Collectors.toList());
    }
    
    private DependencyGraph applyUpgrade(DependencyGraph graph, 
                                        String packageName, 
                                        String newVersion) {
        Map<String, DependencyGraph.DependencyNode> newNodes = new HashMap<>();
        String artifactId = extractArtifactId(packageName);
        
        for (Map.Entry<String, DependencyGraph.DependencyNode> entry : graph.getNodes().entrySet()) {
            DependencyGraph.DependencyNode oldNode = entry.getValue();
            DependencyGraph.DependencyNode newNode = DependencyGraph.DependencyNode.builder()
                .groupId(oldNode.getGroupId())
                .artifactId(oldNode.getArtifactId())
                .version(entry.getKey().equals(artifactId) ? newVersion : oldNode.getVersion())
                .directDependency(oldNode.isDirectDependency())
                .children(new ArrayList<>(oldNode.getChildren()))
                .vulnerabilities(new ArrayList<>())
                .build();
            newNodes.put(entry.getKey(), newNode);
        }
        
        return DependencyGraph.builder().nodes(newNodes).build();
    }
    
    private String extractArtifactId(String packageName) {
        if (packageName.contains(":")) {
            return packageName.substring(packageName.lastIndexOf(':') + 1);
        }
        return packageName;
    }
    
    private RemediationPlan createPlan(SearchState state, 
                                      List<Vulnerability> vulnerabilities) {
        return RemediationPlan.builder()
            .planId(UUID.randomUUID().toString().substring(0, 8))
            .steps(state.steps)
            .totalScore(100.0)
            .build();
    }
    
    private RemediationPlan scorePlan(RemediationPlan plan, 
                                     List<Vulnerability> vulnerabilities) {
        long cvesFixed = plan.getSteps().stream()
            .flatMap(s -> s.getFixedCVEs().stream())
            .distinct()
            .count();
        
        double securityScore = cvesFixed * 50.0;
        double effortScore = plan.getSteps().size() * -10.0;
        double riskScore = 0.0;
        
        plan.setSecurityScore(securityScore);
        plan.setEffortScore(effortScore);
        plan.setRiskScore(riskScore);
        plan.setTotalScore(securityScore + effortScore + riskScore);
        
        return plan;
    }
    
    @RequiredArgsConstructor
    private static class SearchState implements Comparable<SearchState> {
        final DependencyGraph graph;
        final List<RemediationPlan.UpgradeStep> steps;
        final double cost;
        
        @Override
        public int compareTo(SearchState other) {
            return Double.compare(this.cost, other.cost);
        }
    }
}