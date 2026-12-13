package dev.caseintake.api;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** A human title for a document: its subject line if it has one, otherwise its first heading. */
final class DocumentTitles {

    private static final List<String> SUBJECT_PREFIXES = List.of("subject:", "re:");
    private static final int MAX_LENGTH = 140;

    private DocumentTitles() {
    }

    static String titleOf(String text) {
        List<String> lines = Arrays.stream(text.split("\\R")).map(String::strip).filter(l -> !l.isEmpty()).toList();
        Optional<String> subject = lines.stream()
                .filter(l -> SUBJECT_PREFIXES.stream().anyMatch(p -> l.toLowerCase().startsWith(p)))
                .map(l -> l.substring(l.indexOf(':') + 1).strip())
                .filter(s -> !s.isEmpty())
                .findFirst();
        String title = subject.orElse(lines.isEmpty() ? "" : lines.get(0));
        return title.length() > MAX_LENGTH ? title.substring(0, MAX_LENGTH - 1) + "…" : title;
    }
}
