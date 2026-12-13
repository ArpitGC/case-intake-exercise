package dev.caseintake.pipeline;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A source document: its id (file name without extension) and its text file, if it has one.
 * A document that exists only in another format (for example an image-only PDF) has no text.
 */
public record SourceDocument(String id, Path textFile, Path otherFile) {

    public static final String TEXT_EXTENSION = ".txt";

    public boolean hasText() {
        return textFile != null;
    }

    public String readText() {
        try {
            return Files.readString(textFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + textFile, e);
        }
    }

    /** All documents in the given folders (not recursive), sorted by id. */
    public static List<SourceDocument> scan(List<Path> folders) {
        Map<String, Path[]> byId = new LinkedHashMap<>();
        for (Path folder : folders) {
            if (!Files.isDirectory(folder)) {
                throw new IllegalArgumentException("Not a folder: " + folder);
            }
            try (Stream<Path> files = Files.list(folder)) {
                files.filter(Files::isRegularFile).forEach(f -> {
                    String name = f.getFileName().toString();
                    int dot = name.lastIndexOf('.');
                    if (dot <= 0) return;
                    String id = name.substring(0, dot);
                    Path[] slot = byId.computeIfAbsent(id, k -> new Path[2]);
                    if (name.toLowerCase().endsWith(TEXT_EXTENSION)) slot[0] = f;
                    else if (slot[1] == null) slot[1] = f;
                });
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot list " + folder, e);
            }
        }
        List<SourceDocument> docs = new ArrayList<>();
        byId.forEach((id, slot) -> docs.add(new SourceDocument(id, slot[0], slot[1])));
        docs.sort(Comparator.comparing(SourceDocument::id));
        return docs;
    }

    public static Optional<SourceDocument> find(List<Path> folders, String id) {
        return scan(folders).stream().filter(d -> d.id().equals(id)).findFirst();
    }
}
