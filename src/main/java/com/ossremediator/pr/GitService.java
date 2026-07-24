package com.ossremediator.pr;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.*;
import org.springframework.stereotype.Service;

import java.io.File;

@Slf4j
@Service
public class GitService {

    public GitResult createRemediationBranch(String projectPath, String branchName,
                                              String commitMessage, String githubToken) {
        try {
            File repoDir = findGitRoot(new File(projectPath));
            if (repoDir == null) {
                return GitResult.error("Not a Git repository");
            }

            Repository repo = new FileRepositoryBuilder()
                .setGitDir(new File(repoDir, ".git"))
                .build();

            Git git = new Git(repo);
            
            String defaultBranch = detectDefaultBranch(git);
            log.info("Default branch: {}", defaultBranch);
            
            boolean hasChanges = !git.status().call().isClean();
            if (hasChanges) {
                git.stashCreate().call();
            }
            
            git.checkout().setName(defaultBranch).call();
            
            try {
                git.pull().call();
            } catch (Exception e) {
                log.warn("Pull failed: {}", e.getMessage());
            }
            
            git.checkout().setCreateBranch(true).setName(branchName).call();
            
            if (hasChanges) {
                try {
                    git.stashApply().call();
                } catch (Exception e) {
                    log.warn("Stash apply failed: {}", e.getMessage());
                }
            }
            
            git.add().addFilepattern(".").call();
            git.commit()
                .setMessage(commitMessage)
                .setAuthor("OSS Remediator", "oss-remediator@bot.com")
                .call();
            
            String remoteUrl = getRemoteUrl(git);
            if (remoteUrl != null && githubToken != null) {
                pushWithToken(git, remoteUrl, githubToken, branchName);
            }
            
            String commitHash = git.log().setMaxCount(1).call().iterator().next().getName();
            git.close();
            
            return GitResult.success(branchName, commitHash, defaultBranch, remoteUrl);
            
        } catch (Exception e) {
            log.error("Git workflow failed", e);
            return GitResult.error("Git error: " + e.getMessage());
        }
    }

    private File findGitRoot(File start) {
        File current = start;
        while (current != null) {
            if (new File(current, ".git").exists()) return current;
            current = current.getParentFile();
        }
        return null;
    }

    private String detectDefaultBranch(Git git) {
        try {
            String fullBranch = git.getRepository().getFullBranch();
            if (fullBranch != null && fullBranch.startsWith("refs/heads/")) {
                return fullBranch.substring(11);
            }
        } catch (Exception e) {}
        return "main";
    }

    private String getRemoteUrl(Git git) {
        try {
            return git.getRepository().getConfig().getString("remote", "origin", "url");
        } catch (Exception e) {
            return null;
        }
    }

    private void pushWithToken(Git git, String remoteUrl, String token, String branch) {
        try {
            String authUrl = remoteUrl;
            if (remoteUrl.startsWith("https://")) {
                authUrl = remoteUrl.replace("https://", "https://" + token + "@");
            }
            
            git.push()
                .setRemote(authUrl)
                .setRefSpecs(new RefSpec(branch + ":" + branch))
                .setCredentialsProvider(new UsernamePasswordCredentialsProvider(token, ""))
                .call();
            
            log.info("Pushed branch {} to remote", branch);
        } catch (Exception e) {
            log.error("Push failed: {}", e.getMessage());
        }
    }

    @lombok.Data
    @lombok.Builder
    public static class GitResult {
        private boolean success;
        private String branchName;
        private String commitHash;
        private String baseBranch;
        private String remoteUrl;
        private String error;

        public static GitResult success(String branch, String commit, String base, String url) {
            return GitResult.builder()
                .success(true).branchName(branch).commitHash(commit)
                .baseBranch(base).remoteUrl(url).build();
        }

        public static GitResult error(String error) {
            return GitResult.builder().success(false).error(error).build();
        }
    }
}