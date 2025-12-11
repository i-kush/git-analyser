package com.kush.git.analyser.model;

import java.time.OffsetDateTime;

public record RepoStats(
        String org,
        String repoFullName,
        String repoHtmlUrl,
        int commitsLast90d,
        OffsetDateTime lastCommitDate,
        String contributorTop1,
        String contributorTop2,
        String contributorTop3,
        String contributorTop4,
        String contributorTop5,
        String languageTop1,
        String languageTop2,
        long languageTop1Bytes,
        long languageTop2Bytes
) {
}
