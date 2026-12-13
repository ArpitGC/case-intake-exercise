package dev.caseintake.api;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Where the API finds the repository data. All paths are relative to {@code root}. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String root, String catalog, String documents, String out, String reviewState) {

    public Path rootPath() {
        return Path.of(root == null || root.isBlank() ? "." : root).toAbsolutePath().normalize();
    }

    public Path catalogPath() {
        return rootPath().resolve(catalog);
    }

    public List<Path> documentFolders() {
        return Arrays.stream(documents.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(rootPath()::resolve).toList();
    }

    public Path outPath() {
        return rootPath().resolve(out);
    }

    public Path reviewStatePath() {
        return rootPath().resolve(reviewState);
    }
}
