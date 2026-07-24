package com.ossremediator.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScanResult {
    private List<Vulnerability> vulnerabilities;
    private DependencyGraph dependencyGraph;
    private int totalDependencies;
    private int vulnerableDependencies;
    private Instant scanTime;
    private String scanMethod;
}