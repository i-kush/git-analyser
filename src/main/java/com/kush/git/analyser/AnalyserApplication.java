package com.kush.git.analyser;

import com.kush.git.analyser.config.GitHubConfig;
import com.kush.git.analyser.export.CsvExporter;
import com.kush.git.analyser.github.GitHubService;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@Slf4j
public class AnalyserApplication implements CommandLineRunner {

    @Autowired
    private GitHubConfig gitHubConfig;

    @Autowired
    private GitHubService gitHubService;

    @Autowired
    private CsvExporter csvExporter;

    public static void main(String[] args) {
        SpringApplication.run(AnalyserApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        String org = gitHubConfig.org();
        if (org == null || org.isBlank()) {
            log.error("GitHub org is not set. Provide via application.yml github.org or --org=<org> argument");
            return;
        }

        log.info("Collecting GitHub statistics for org '{}' using {}", org, gitHubConfig.url());
        var stats = gitHubService.collectOrgStats(org);
        var outputPath = csvExporter.export(stats, "result.csv");
        log.info("CSV exported to {}", (Object) outputPath);
    }
}
