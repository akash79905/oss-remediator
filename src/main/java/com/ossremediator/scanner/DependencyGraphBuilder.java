package com.ossremediator.scanner;

import com.ossremediator.domain.DependencyGraph;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class DependencyGraphBuilder {

    public DependencyGraph buildGraph(String projectPath) {
        File pomFile = resolvePomFile(projectPath);

        if (pomFile == null) {
            log.warn("No pom.xml found at {}", projectPath);
            return DependencyGraph.builder()
                .nodes(new HashMap<>())
                .build();
        }

        Map<String, DependencyGraph.DependencyNode> nodes = parsePomXml(pomFile);

        return DependencyGraph.builder()
            .nodes(nodes)
            .build();
    }

    private File resolvePomFile(String projectPath) {
        File path = new File(projectPath);

        if (path.isFile() && path.getName().equals("pom.xml")) {
            return path;
        }

        File pomInDir = new File(path, "pom.xml");
        if (pomInDir.exists()) {
            return pomInDir;
        }

        return null;
    }

    private Map<String, DependencyGraph.DependencyNode> parsePomXml(File pomFile) {
        Map<String, DependencyGraph.DependencyNode> nodes = new HashMap<>();

        try {
            String content = Files.readString(pomFile.toPath());

            // Extract properties first
            Map<String, String> properties = new HashMap<>();

            // Find properties section
            int propsStart = content.indexOf("<properties>");
            int propsEnd = content.indexOf("</properties>");
            if (propsStart >= 0 && propsEnd > propsStart) {
                String propsSection = content.substring(propsStart, propsEnd);
                Matcher m = Pattern.compile("<([^>]+)>([^<]+)</\\1>").matcher(propsSection);
                while (m.find()) {
                    String key = m.group(1).trim();
                    String value = m.group(2).trim();
                    if (!key.startsWith("/")) {
                        properties.put(key, value);
                    }
                }
            }

            // Find dependencies section
            int depStart = content.indexOf("<dependencies>");
            int depEnd = content.indexOf("</dependencies>");

            if (depStart >= 0 && depEnd > depStart) {
                String depSection = content.substring(depStart, depEnd);

                // Split by <dependency> tags
                String[] deps = depSection.split("<dependency>");

                for (String dep : deps) {
                    if (!dep.contains("<groupId>")) continue;

                    String groupId = extractTag(dep, "groupId");
                    String artifactId = extractTag(dep, "artifactId");
                    String version = extractTag(dep, "version");

                    // Resolve property references like ${spring.version}
                    if (version != null && version.startsWith("${") && version.endsWith("}")) {
                        String propName = version.substring(2, version.length() - 1);
                        String resolved = properties.get(propName);
                        if (resolved != null) {
                            version = resolved;
                        }
                    }

                    if (groupId != null && artifactId != null && version != null) {
                        log.info("Parsed dependency: {}:{}:{}", groupId, artifactId, version);

                        nodes.put(artifactId, DependencyGraph.DependencyNode.builder()
                            .groupId(groupId)
                            .artifactId(artifactId)
                            .version(version)
                            .directDependency(true)
                            .children(new ArrayList<>())
                            .vulnerabilities(new ArrayList<>())
                            .build());
                    }
                }
            }

        } catch (IOException e) {
            log.error("Failed to parse pom.xml", e);
        }

        log.info("Parsed {} direct dependencies from pom.xml", nodes.size());
        return nodes;
    }

    private String extractTag(String content, String tagName) {
        Pattern pattern = Pattern.compile(
            "<" + tagName + ">\\s*([^<]+?)\\s*</" + tagName + ">",
            Pattern.DOTALL
        );
        Matcher matcher = pattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return null;
    }
}
