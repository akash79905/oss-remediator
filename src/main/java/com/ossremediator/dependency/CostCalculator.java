package com.ossremediator.dependency;

import com.ossremediator.domain.*;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CostCalculator {
    
    public double calculateCost(DependencyGraph graph, List<Vulnerability> vulnerabilities) {
        double cost = 0.0;
        
        // Count remaining vulnerabilities
        for (Vulnerability vuln : vulnerabilities) {
            String artifactId = extractArtifactId(vuln.getAffectedPackage());
            DependencyGraph.DependencyNode node = graph.getNode(artifactId);
            
            if (node != null && node.getVersion().equals(vuln.getCurrentVersion())) {
                switch (vuln.getSeverity()) {
                    case "CRITICAL": cost -= 100.0; break;
                    case "HIGH": cost -= 70.0; break;
                    case "MEDIUM": cost -= 40.0; break;
                    case "LOW": cost -= 10.0; break;
                }
            }
        }
        
        return cost;
    }
    
    private String extractArtifactId(String packageName) {
        if (packageName.contains(":")) {
            return packageName.substring(packageName.lastIndexOf(':') + 1);
        }
        return packageName;
    }
}