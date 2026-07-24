package com.ossremediator.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DependencyGraph {
    private Map<String, DependencyNode> nodes;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DependencyNode {
        private String groupId;
        private String artifactId;
        private String version;
        private boolean directDependency;
        private List<String> children;
        private List<String> vulnerabilities;
        
        public String getCoordinate() {
            return groupId + ":" + artifactId;
        }
    }
    
    public DependencyNode getNode(String artifactId) {
        return nodes != null ? nodes.get(artifactId) : null;
    }
    
    public List<DependencyNode> getVulnerableNodes() {
        if (nodes == null) return Collections.emptyList();
        return nodes.values().stream()
            .filter(n -> n.getVulnerabilities() != null && !n.getVulnerabilities().isEmpty())
            .toList();
    }
}