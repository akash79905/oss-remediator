package com.ossremediator.impact;

import com.ossremediator.domain.DependencyGraph;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

@Slf4j
@Component
public class CodeUsageAnalyzer {
    
    public CodeUsageResult analyzeUsage(String projectPath,
                                        String packageName,
                                        DependencyGraph.DependencyNode node) {
        
        List<String> javaFiles = findJavaFiles(projectPath);
        
        List<String> vulnerableApis = getVulnerableApis(packageName);
        
        List<ApiUsage> usages = new ArrayList<>();
        
        for (String file : javaFiles) {
            try {
                String content = Files.readString(Path.of(file));
                
                for (String api : vulnerableApis) {
                    if (content.contains(api)) {
                        usages.add(new ApiUsage(file, api, countOccurrences(content, api)));
                    }
                }
            } catch (IOException e) {
                log.debug("Could not read file: {}", file);
            }
        }
        
        return new CodeUsageResult(
            !usages.isEmpty(),
            usages.size(),
            javaFiles.size(),
            usages
        );
    }
    
    private List<String> findJavaFiles(String projectPath) {
        try {
            return Files.walk(Path.of(projectPath))
                .filter(p -> p.toString().endsWith(".java"))
                .filter(p -> !p.toString().contains("/test/"))
                .filter(p -> !p.toString().contains("/target/"))
                .map(Path::toString)
                .collect(Collectors.toList());
        } catch (IOException e) {
            log.error("Failed to find Java files", e);
            return Collections.emptyList();
        }
    }
    
    private List<String> getVulnerableApis(String packageName) {
        // Known vulnerable APIs for common libraries
        if (packageName.contains("jackson")) {
            return List.of(
                "ObjectMapper",
                "readValue",
                "enableDefaultTyping",
                "@JsonTypeInfo",
                "deserialize"
            );
        } else if (packageName.contains("log4j")) {
            return List.of(
                "LogManager",
                "Logger",
                "log",
                "info",
                "error"
            );
        }
        
        return List.of("import");
    }
    
    private int countOccurrences(String content, String search) {
        int count = 0;
        int index = 0;
        while ((index = content.indexOf(search, index)) != -1) {
            count++;
            index += search.length();
        }
        return count;
    }
    
    public record CodeUsageResult(
        boolean vulnerablePathUsed,
        int apiUsagesFound,
        int totalFiles,
        List<ApiUsage> usages
    ) {}
    
    public record ApiUsage(
        String file,
        String api,
        int occurrences
    ) {}
}