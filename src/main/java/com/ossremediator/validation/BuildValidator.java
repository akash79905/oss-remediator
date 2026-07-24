package com.ossremediator.validation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.*;

@Slf4j
@Component
public class BuildValidator {
    
    public BuildResult build(String projectPath) {
        try {
            ProcessBuilder pb = new ProcessBuilder("mvn", "clean", "compile", "-q");
            pb.directory(new File(projectPath));
            
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            String errorOutput = new String(process.getErrorStream().readAllBytes());
            
            int exitCode = process.waitFor();
            
            boolean success = exitCode == 0;
            
            if (success) {
                log.info("Build successful for {}", projectPath);
            } else {
                log.warn("Build failed for {}: {}", projectPath, errorOutput);
            }
            
            return new BuildResult(success, output + errorOutput);
            
        } catch (Exception e) {
            log.error("Build failed with exception", e);
            return new BuildResult(false, e.getMessage());
        }
    }
    
    public record BuildResult(boolean success, String output) {}
}