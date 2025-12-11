package com.kush.git.analyser.github;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kush.git.analyser.config.GitHubConfig;
import com.kush.git.analyser.model.OrgRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class GitHubHttpClient {

    private final GitHubConfig config;
    private final HttpClient http;
    private final ObjectMapper mapper;

    private static String nextLink(String linkHeader) {
        if (linkHeader == null) return null;
        // Format: <url1>; rel="next", <url2>; rel="last" ...
        for (String part : linkHeader.split(",")) {
            String[] seg = part.trim().split(";\\s*");
            if (seg.length >= 2 && seg[1].contains("rel=\"next\"")) {
                String url = seg[0].trim();
                if (url.startsWith("<") && url.endsWith(">")) {
                    return url.substring(1, url.length() - 1);
                }
                return url;
            }
        }
        return null;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public List<OrgRepo> listOrgRepos(String org) throws JsonProcessingException {
        String url = config.url() + "/orgs/" + enc(org) + "/repos?per_page=100&type=all&sort=full_name";
        List<OrgRepo> all = new ArrayList<>();
        while (url != null) {
            var resp = get(url);
            OrgRepo[] page = mapper.readValue(resp.body(), OrgRepo[].class);
            all.addAll(Arrays.asList(page));
            url = nextLink(resp.headers().firstValue("Link").orElse(null));
        }
        return all;
    }

    public int countCommits(String owner, String repo, Instant since, Instant until) throws JsonProcessingException {
        String base = config.url() + "/repos/" + enc(owner) + "/" + enc(repo) + "/commits?per_page=100" +
                "&since=" + enc(since.toString()) + "&until=" + enc(until.toString());
        int count = 0;
        String url = base;
        while (url != null) {
            var resp = get(url);
            List<?> page = mapper.readValue(resp.body(), new TypeReference<List<Object>>() {
            });
            count += page.size();
            url = nextLink(resp.headers().firstValue("Link").orElse(null));
        }
        return count;
    }

    public OffsetDateTime findLastCommitDate(String owner, String repo) throws JsonProcessingException {
        String url = config.url() + "/repos/" + enc(owner) + "/" + enc(repo) + "/commits?per_page=1";
        var resp = get(url);
        var list = mapper.readValue(resp.body(), List.class);
        if (list.isEmpty()) {
            return null;
        }
        Map<?, ?> first = (Map<?, ?>) list.getFirst();
        Map<?, ?> commit = (Map<?, ?>) first.get("commit");
        if (commit == null) {
            return null;
        }
        Map<?, ?> author = (Map<?, ?>) commit.get("author");
        if (author == null) {

            return null;
        }
        String date = Objects.toString(author.get("date"), null);
        return date == null ? null : OffsetDateTime.parse(date);
    }

    public Map<String, ContributorAgg> countContributors(String owner, String repo, Instant since, Instant until) throws JsonProcessingException {
        String url = config.url() + "/repos/" + enc(owner) + "/" + enc(repo) + "/commits?per_page=100" +
                "&since=" + enc(since.toString()) + "&until=" + enc(until.toString());
        Map<String, ContributorAgg> counts = new HashMap<>();
        while (url != null) {
            var resp = get(url);
            var page = mapper.readValue(resp.body(), List.class);
            for (Object item : page) {
                Map<?, ?> commit = (Map<?, ?>) item;
                Map<?, ?> authorUser = (Map<?, ?>) commit.get("author");
                String login = authorUser != null ? Objects.toString(authorUser.get("login"), null) : null;
                Map<?, ?> c = (Map<?, ?>) commit.get("commit");
                Map<?, ?> ca = c != null ? (Map<?, ?>) c.get("author") : null;
                String fullName = ca != null ? Objects.toString(ca.get("name"), null) : null;

                // Skip bots (dependabot et al.)
                String botCheck = (login != null ? login : "") + " " + (fullName != null ? fullName : "");
                if (botCheck.contains("dependabot") || botCheck.contains("github-actions")) {
                    continue;
                }

                // Build display label and stable key
                String label;
                if (login != null && fullName != null && !fullName.equalsIgnoreCase(login)) {
                    label = login + " " + fullName;
                } else if (login != null) {
                    label = login;
                } else if (fullName != null) {
                    label = fullName;
                } else {
                    continue;
                }
                String key = login != null ? login : label;

                counts.merge(key, new ContributorAgg(label, 1), (oldVal, newVal) -> new ContributorAgg(oldVal.label, oldVal.count + 1));
            }
            url = nextLink(resp.headers().firstValue("Link").orElse(null));
        }
        return counts;
    }

    public Map<String, Long> getLanguages(String owner, String repo) throws JsonProcessingException {
        String url = config.url() + "/repos/" + enc(owner) + "/" + enc(repo) + "/languages";
        var resp = get(url);
        Map<String, Long> map = mapper.readValue(resp.body(), new TypeReference<>() {
        });
        return map == null ? Collections.emptyMap() : map;
    }

    public PrCounts countPrs(String owner, String repo, Instant since) throws JsonProcessingException {
        int opened = searchIssuesTotal("type:pr repo:" + owner + "/" + repo + " created:>=" + since.toString());
        int closed = searchIssuesTotal("type:pr repo:" + owner + "/" + repo + " closed:>=" + since);
        return new PrCounts(opened, closed);
    }

    private int searchIssuesTotal(String q) throws JsonProcessingException {
        String url = config.url() + "/search/issues?q=" + enc(q) + "&per_page=1";
        var resp = get(url);
        Map<?, ?> map = mapper.readValue(resp.body(), Map.class);
        Object tc = map.get("total_count");
        return tc == null ? 0 : ((Number) tc).intValue();
    }

    private HttpResponse<String> get(String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                                         .GET()
                                         .header("Accept", "application/vnd.github+json")
                                         .header("User-Agent", "git-analyser")
                                         .header("Authorization", "Bearer " + config.token())
                                         .build();
        try {
            HttpResponse<String> resp = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 403 && resp.headers().firstValue("X-RateLimit-Remaining").orElse("1").equals("0")) {
                long reset = resp.headers().firstValue("X-RateLimit-Reset").map(Long::parseLong).orElse(0L);
                long waitMs = Math.max(0, reset * 1000 - System.currentTimeMillis());
                long sleepMs = Math.min(waitMs, TimeUnit.MINUTES.toMillis(2));
                log.warn("Rate limit exceeded. Sleeping {} ms", sleepMs);
                Thread.sleep(sleepMs);
                return http.send(request, HttpResponse.BodyHandlers.ofString());
            }
            if (resp.statusCode() >= 400) {
                throw new IllegalArgumentException("GitHub API error " + resp.statusCode() + ": " + resp.body());
            }
            return resp;
        } catch (InterruptedException | IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public record PrCounts(
            int opened,
            int closed
    ) {
    }

    public record ContributorAgg(String label, int count) {}
}
