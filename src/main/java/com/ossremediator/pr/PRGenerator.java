package com.ossremediator.pr;

import com.ossremediator.domain.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

@Slf4j
@Component
public class PRGenerator {

    /**
     * Apply remediation plan to actual project files
     */
    public ExecutionResult applyPlan(RemediationPlan plan, String projectPath) {
        List<String> errors = new ArrayList<>();
        int filesChanged = 0;

        try {
            File pomFile = findPomFile(projectPath);
            if (pomFile == null) {
                return ExecutionResult.builder()
                    .success(false)
                    .errors(List.of("pom.xml not found"))
                    .build();
            }

            String content = Files.readString(pomFile.toPath());
            String originalContent = content;

            for (RemediationPlan.UpgradeStep step : plan.getSteps()) {
                try {
                    String artifactId = step.getArtifactId();
                    if (artifactId.contains(":")) {
                        artifactId = artifactId.substring(artifactId.lastIndexOf(':') + 1);
                    }

                    String oldVersion = step.getFromVersion();
                    String newVersion = step.getToVersion();

                    log.info("Updating {}: {} -> {}", artifactId, oldVersion, newVersion);
                    content = updateDependencyVersion(content, artifactId, oldVersion, newVersion);

                    if (!content.equals(originalContent)) {
                        filesChanged++;
                        originalContent = content;
                        log.info("  Updated {} to {}", artifactId, newVersion);
                    }
                } catch (Exception e) {
                    log.error("Failed to update {}: {}", step.getArtifactId(), e.getMessage());
                    errors.add("Failed: " + step.getArtifactId());
                }
            }

            if (filesChanged > 0) {
                Files.copy(pomFile.toPath(),
                    Path.of(pomFile.getParent(), "pom.xml.backup"),
                    StandardCopyOption.REPLACE_EXISTING);
                Files.writeString(pomFile.toPath(), content);
                log.info("Updated pom.xml (backup: pom.xml.backup)");
            }

            return ExecutionResult.builder()
                .success(errors.isEmpty())
                .planId(plan.getPlanId())
                .filesChanged(filesChanged)
                .errors(errors.isEmpty() ? null : errors)
                .executionTime(Instant.now())
                .build();

        } catch (IOException e) {
            log.error("Failed to apply plan", e);
            return ExecutionResult.builder()
                .success(false)
                .errors(List.of("IO Error: " + e.getMessage()))
                .build();
        }
    }

    private String updateDependencyVersion(String pomContent, String artifactId,
                                            String oldVersion, String newVersion) {
        String[] lines = pomContent.split("\n");
        StringBuilder result = new StringBuilder();
        boolean inTargetDependency = false;

        for (String line : lines) {
            if (line.trim().equals("<artifactId>" + artifactId + "</artifactId>")) {
                inTargetDependency = true;
                result.append(line).append("\n");
                continue;
            }

            if (inTargetDependency && line.contains("<version>") && line.contains(oldVersion)) {
                String updatedLine = line.replace(oldVersion, newVersion);
                result.append(updatedLine).append("\n");
                continue;
            }

            if (line.trim().equals("</dependency>")) {
                inTargetDependency = false;
            }

            result.append(line).append("\n");
        }

        return result.toString();
    }

    private File findPomFile(String projectPath) {
        File path = new File(projectPath);
        if (path.isFile() && path.getName().equals("pom.xml")) return path;
        File pomInDir = new File(path, "pom.xml");
        if (pomInDir.exists()) return pomInDir;
        return null;
    }

   public String generatePRDescription(RemediationPlan plan, 
                                     long vulnerabilitiesFixed,
                                     String executionId) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 🔒 Security Remediation\n\n");
        sb.append("| Metric | Value |\n|---|---|\n");
        sb.append("| Vulnerabilities Fixed | ").append(vulnerabilitiesFixed).append(" |\n");
        sb.append("| Security Score | ").append(plan.getSecurityScore()).append(" |\n");
        sb.append("| Execution ID | ").append(executionId).append(" |\n\n");

        sb.append("### Changes\n\n");
        sb.append("| Package | From | To | CVEs |\n|---|---|---|---|\n");

        for (RemediationPlan.UpgradeStep step : plan.getSteps()) {
            String name = step.getArtifactId();
            if (name.contains(":")) name = name.substring(name.lastIndexOf(':') + 1);
            sb.append("| ").append(name)
                .append(" | ").append(step.getFromVersion())
                .append(" | ").append(step.getToVersion())
                .append(" | ").append(String.join(", ", step.getFixedCVEs()))
                .append(" |\n");
        }

        sb.append("\n### Rollback\n```bash\ncp pom.xml.backup pom.xml\n```\n");
        sb.append("\n*Generated by OSS Remediator with Gemini AI*\n");
        return sb.toString();
    }

    public boolean rollback(String projectPath) {
        try {
            File pomFile = findPomFile(projectPath);
            File backupFile = new File(pomFile.getParent(), "pom.xml.backup");
            if (backupFile.exists()) {
                Files.copy(backupFile.toPath(), pomFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return true;
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }
}