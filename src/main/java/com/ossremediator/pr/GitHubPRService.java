package com.ossremediator.pr;

import lombok.extern.slf4j.Slf4j;
import org.kohsuke.github.*;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class GitHubPRService {

    public PRResult createPullRequest(String repoFullName, String title, String description,
                                       String headBranch, String baseBranch, String githubToken) {
        try {
            GitHub github = new GitHubBuilder().withOAuthToken(githubToken).build();
            GHRepository repo = github.getRepository(repoFullName);

            // Correct API: createPullRequest(title, body, head, base)
            GHPullRequest pr = repo.createPullRequest(
                title,
                description,
                headBranch,
                baseBranch
            );

            log.info("PR Created: {}", pr.getHtmlUrl());
            return PRResult.success(pr.getNumber(), pr.getHtmlUrl().toString(), pr.getTitle());

        } catch (Exception e) {
            log.error("Failed to create PR: {}", e.getMessage());
            return PRResult.manual(
                "Manual PR: Branch " + headBranch + " → " + baseBranch + "\nTitle: " + title);
        }
    }

    public static String extractRepoName(String remoteUrl) {
        if (remoteUrl == null) return null;
        if (remoteUrl.contains("github.com")) {
            String[] parts = remoteUrl.split("github\\.com/");
            if (parts.length > 1) return parts[1].replace(".git", "");
        }
        if (remoteUrl.startsWith("git@github.com:")) {
            return remoteUrl.substring(15).replace(".git", "");
        }
        return null;
    }

    @lombok.Data
    @lombok.Builder
    public static class PRResult {
        private boolean success;
        private int prNumber;
        private String prUrl;
        private String title;
        private String manualInstructions;

        public static PRResult success(int number, String url, String title) {
            return PRResult.builder().success(true).prNumber(number).prUrl(url).title(title).build();
        }

        public static PRResult manual(String instructions) {
            return PRResult.builder().success(false).manualInstructions(instructions).build();
        }
    }
}