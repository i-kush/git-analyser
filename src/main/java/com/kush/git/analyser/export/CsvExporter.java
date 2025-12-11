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
            "Org",
            "Repo URL",
            "Commits",
            "Last commit",
            "Contributor top1",
            "Contributor top2",
            "Contributor top3",
            "Contributor top4",
            "Contributor top5",
            "Language top1",
            "Language top1 bytes",
            "Language top2",
            "Language top2 bytes"
    };

    public String export(List<RepoStats> stats, String outPath) throws IOException {
        Path path = Path.of(outPath);
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader(HEADERS).get();
        try (var writer = new OutputStreamWriter(Files.newOutputStream(path), StandardCharsets.UTF_8);
             var printer = new CSVPrinter(writer, format)) {
            for (RepoStats s : stats) {
                printer.printRecord(
                        s.org(),
                        s.repoHtmlUrl(),
                        s.commitsLast90d(),
                        s.lastCommitDate() == null ? "" : s.lastCommitDate().toLocalDate().toString(),
                        s.contributorTop1(),
                        s.contributorTop2(),
                        s.contributorTop3(),
                        s.contributorTop4(),
                        s.contributorTop5(),
                        s.languageTop1(),
                        s.languageTop1Bytes(),
                        s.languageTop2(),
                        s.languageTop2Bytes()
                );
            }
        }
        return path.toAbsolutePath().toString();
    }
}
