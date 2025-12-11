package com.kush.git.analyser.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.List;

@ConfigurationProperties("github")
public record GitHubConfig(
        String url,
        String token,
        List<String> orgs
) {
}
