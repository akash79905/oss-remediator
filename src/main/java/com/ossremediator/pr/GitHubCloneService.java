package com.ossremediator.pr;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class GitHubCloneService {

    private static final String WORKSPACE_DIR = System.getProperty("java.io.tmpdir") + "/oss-remediator/";

    public CloneResult cloneRepository(String repoUrl, String githubToken, String branch) {
        String repoName = extractRepoName(repoUrl);
        String workspaceId = UUID.randomUUID().toString().substring(0, 8);
        File cloneDir = new File(WORKSPACE_DIR + repoName + "-" + workspaceId);

        try {
            log.info("Cloning {} to {}", repoUrl, cloneDir.getAbsolutePath());
            Files.createDirectories(cloneDir.toPath());

            if (cloneDir.exists()) {
                deleteDirectory(cloneDir);
            }

            String cloneUrl = repoUrl;
            if (githubToken != null && !githubToken.isEmpty()) {
                cloneUrl = repoUrl.replace("https://", "https://" + githubToken + "@");
            }

            Git git = Git.cloneRepository()
                .setURI(cloneUrl)
                .setDirectory(cloneDir)
                .setBranch(branch != null ? branch : "main")
                .call();

            String clonedBranch = git.getRepository().getBranch();
            log.info("Cloned {} (branch: {})", repoName, clonedBranch);
            git.close();

            return CloneResult.success(cloneDir.getAbsolutePath(), repoName, clonedBranch, repoUrl);

        } catch (Exception e) {
            log.error("Clone failed: {}", e.getMessage());
            return CloneResult.error("Clone failed: " + e.getMessage());
        }
    }

    public CloneResult cloneFromWebhook(Map<String, Object> payload, String githubToken) {
        Map<String, Object> repository = (Map<String, Object>) payload.get("repository");
        String cloneUrl = (String) repository.get("clone_url");
        String defaultBranch = (String) repository.get("default_branch");
        return cloneRepository(cloneUrl, githubToken, defaultBranch);
    }

    public void cleanup(String projectPath) {
        try {
            File dir = new File(projectPath);
            if (dir.exists() && dir.getAbsolutePath().contains("oss-remediator")) {
                deleteDirectory(dir);
            }
        } catch (Exception e) {
            log.warn("Cleanup failed: {}", e.getMessage());
        }
    }

    public List<String> listClonedRepos() {
        try {
            File workspace = new File(WORKSPACE_DIR);
            if (!workspace.exists()) return List.of();
            return Files.list(workspace.toPath()).map(Path::toString).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private String extractRepoName(String repoUrl) {
        if (repoUrl == null) return "unknown";
        String name = repoUrl.substring(repoUrl.lastIndexOf('/') + 1);
        return name.replace(".git", "");
    }

    private void deleteDirectory(File dir) throws IOException {
        if (dir.exists()) {
            Files.walk(dir.toPath())
                .sorted(Comparator.reverseOrder())
                .map(Path::toFile)
                .forEach(File::delete);
        }
    }

    @lombok.Data
    @lombok.Builder
    public static class CloneResult {
        private boolean success;
        private String projectPath;
        private String repoName;
        private String branch;
        private String originalUrl;
        private String error;

        public static CloneResult success(String path, String name, String branch, String url) {
            return CloneResult.builder()
                .success(true).projectPath(path)
                .repoName(name).branch(branch).originalUrl(url).build();
        }

        public static CloneResult error(String error) {
            return CloneResult.builder().success(false).error(error).build();
        }
    }
}