package com.kush.git.analyser;

import com.kush.git.analyser.config.GitHubConfig;
import com.kush.git.analyser.export.CsvExporter;
import com.kush.git.analyser.github.GitHubService;
import com.kush.git.analyser.model.RepoStats;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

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

    static void main(String[] args) {
        SpringApplication.run(AnalyserApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        List<String> orgs = gitHubConfig.orgs();
        if (orgs.isEmpty()) {
            log.error("No GitHub orgs configured. Provide via application.yml github.orgs: [org1, org2]");
            return;
        }

        log.info("Collecting GitHub statistics for orgs {} using {}", orgs, gitHubConfig.url());
        List<RepoStats> all = new ArrayList<>();
        for (String org : orgs) {
            var stats = gitHubService.collectOrgStats(org);
            all.addAll(stats);
        }
        var outputPath = csvExporter.export(all, "result.csv");
        log.info("CSV exported to {}", outputPath);
    }
}
