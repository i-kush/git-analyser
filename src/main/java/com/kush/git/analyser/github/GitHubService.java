package com.kush.git.analyser.github;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.kush.git.analyser.model.OrgRepo;
import com.kush.git.analyser.model.RepoStats;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class GitHubService {

    private final GitHubHttpClient client;

    public List<RepoStats> collectOrgStats(String org) throws JsonProcessingException {
        List<OrgRepo> repos = client.listOrgRepos(org);
        log.info("Found {} repositories in org {}", repos.size(), org);

        Instant since = Instant.now().minusSeconds(90L * 24 * 3600);
        Instant until = Instant.now();

        List<RepoStats> result = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<RepoStats>> futures = new ArrayList<>();
            for (OrgRepo repo : repos) {
                Callable<RepoStats> task = () -> {
                    try {
                        String owner = repo.owner().login();
                        String name = repo.name();

                        int commits90 = client.countCommits(owner, name, since, until);
                        OffsetDateTime lastCommit = client.findLastCommitDate(owner, name);

                        Map<String, GitHubHttpClient.ContributorAgg> contrib = client.countContributors(owner, name, since, until);
                        // top 5 contributors by commits as separate fields (label only, no counts)
                        List<String> topContribList = contrib.values().stream()
                                                             .sorted(java.util.Comparator.comparingInt(GitHubHttpClient.ContributorAgg::count).reversed())
                                                             .limit(5)
                                                             .map(GitHubHttpClient.ContributorAgg::label)
                                                             .toList();

                        Map<String, Long> langs = client.getLanguages(owner, name);
                        List<Map.Entry<String, Long>> topLangEntries = langs.entrySet().stream()
                                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                                .limit(2)
                                .toList();
                        String lang1 = topLangEntries.size() > 0 ? topLangEntries.get(0).getKey() : "";
                        String lang2 = topLangEntries.size() > 1 ? topLangEntries.get(1).getKey() : "";
                        long lang1Bytes = topLangEntries.size() > 0 ? topLangEntries.get(0).getValue() : 0L;
                        long lang2Bytes = topLangEntries.size() > 1 ? topLangEntries.get(1).getValue() : 0L;

                        return new RepoStats(
                                org,
                                repo.fullName(),
                                repo.htmlUrl(),
                                commits90,
                                lastCommit,
                                topContribList.size() > 0 ? topContribList.get(0) : "",
                                topContribList.size() > 1 ? topContribList.get(1) : "",
                                topContribList.size() > 2 ? topContribList.get(2) : "",
                                topContribList.size() > 3 ? topContribList.get(3) : "",
                                topContribList.size() > 4 ? topContribList.get(4) : "",
                                lang1,
                                lang2,
                                lang1Bytes,
                                lang2Bytes
                        );
                    } catch (Exception ex) {
                        log.warn("Failed to collect stats for repo {}: {}", repo.fullName(), ex.getMessage());
                        return null;
                    }
                };
                futures.add(executor.submit(task));
            }
            for (Future<RepoStats> f : futures) {
                try {
                    RepoStats s = f.get();
                    if (s != null) {
                        result.add(s);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                } catch (ExecutionException e) {
                    // Already logged inside task; continue
                }
            }
        }

        // sort by org, then repo for stable CSV
        result.sort(Comparator.comparing(RepoStats::org).thenComparing(RepoStats::repoFullName));
        return result;
    }
}
