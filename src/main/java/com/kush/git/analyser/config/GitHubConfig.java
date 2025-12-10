package com.kush.git.analyser.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("github")
public record GitHubConfig(
        String url,
        String token,
        String org
) {
}
