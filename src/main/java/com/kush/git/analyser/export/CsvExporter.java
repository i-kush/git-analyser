package com.kush.git.analyser.export;

import com.kush.git.analyser.model.RepoStats;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class CsvExporter {

    private static final String[] HEADERS = new String[]{
            "repo_full_name",
            "repo_html_url",
            "commits_last_90d",
            "last_commit_date",
            "prs_opened_90d",
            "prs_closed_90d",
            "contributor_top1",
            "contributor_top2",
            "contributor_top3",
            "contributor_top4",
            "contributor_top5",
            "language_top1",
            "language_top2"
    };

    public String export(List<RepoStats> stats, String outPath) {
        Path path = Path.of(outPath);
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader(HEADERS).get();
        try (var writer = new OutputStreamWriter(Files.newOutputStream(path), StandardCharsets.UTF_8);
             var printer = new CSVPrinter(writer, format)) {
            for (RepoStats s : stats) {
                printer.printRecord(
                        s.repoFullName(),
                        s.repoHtmlUrl(),
                        s.commitsLast90d(),
                        s.lastCommitDate() == null ? "" : s.lastCommitDate().toString(),
                        s.prsOpened90d(),
                        s.prsClosed90d(),
                        s.contributorTop1(),
                        s.contributorTop2(),
                        s.contributorTop3(),
                        s.contributorTop4(),
                        s.contributorTop5(),
                        s.languageTop1(),
                        s.languageTop2()
                );
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return path.toAbsolutePath().toString();
    }
}
