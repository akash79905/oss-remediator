package com.ossremediator.dependency;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class VersionResolver {
    
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    
    public List<String> getAvailableVersions(String groupId, String artifactId) {
        try {
            String url = String.format(
                "https://search.maven.org/solrsearch/select?q=g:%s+AND+a:%s&core=gav&rows=50&wt=json",
                groupId, artifactId
            );
            
            Request request = new Request.Builder().url(url).build();
            
            try (Response response = httpClient.newCall(request).execute()) {
                String json = response.body().string();
                return parseVersions(json);
            }
            
        } catch (IOException e) {
            log.warn("Failed to get versions for {}:{}: {}", groupId, artifactId, e.getMessage());
            return Collections.emptyList();
        }
    }
    
    private List<String> parseVersions(String json) {
        List<String> versions = new ArrayList<>();
        
        try {
            Map<String, Object> response = objectMapper.readValue(json, Map.class);
            Map<String, Object> resp = (Map<String, Object>) response.get("response");
            List<Map<String, Object>> docs = (List<Map<String, Object>>) resp.get("docs");
            
            if (docs != null) {
                for (Map<String, Object> doc : docs) {
                    String version = (String) doc.get("v");
                    if (version != null) {
                        versions.add(version);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse Maven versions", e);
        }
        
        return versions;
    }
}