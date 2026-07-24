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
public class ExecutionResult {
    private boolean success;
    private String planId;
    private int filesChanged;
    private int testsRun;
    private int testsPassed;
    private String buildOutput;
    private List<String> errors;
    private Instant executionTime;
}