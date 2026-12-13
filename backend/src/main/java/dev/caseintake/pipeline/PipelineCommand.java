package dev.caseintake.pipeline;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.caseintake.CaseIntakeApplication;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.catalog.CatalogLoader;
import dev.caseintake.llm.LlmClient;
import dev.caseintake.llm.LlmClientFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * The pipeline command.
 * <pre>
 *   pipeline --mode=live|replay
 *            [--catalog=catalog/field_catalog.json]
 *            [--docs=documents,documents/stretch]
 *            [--fixtures=fixtures] [--out=out]
 *            [--only=D01,D04]
 * </pre>
 * live: calls the configured model and records every exchange under fixtures/.
 * replay: answers from fixtures/ only, no key and no network.
 */
@Component
@Profile(CaseIntakeApplication.PIPELINE_COMMAND)
public class PipelineCommand implements ApplicationRunner, ExitCodeGenerator {

    public static final String MODE_LIVE = "live";
    public static final String MODE_REPLAY = "replay";
    private static final Logger log = LoggerFactory.getLogger(PipelineCommand.class);

    private final ObjectMapper mapper;
    private final LlmClientFactory llmFactory;
    private final DuplicateProperties duplicates;
    private int exitCode;

    public PipelineCommand(ObjectMapper mapper, LlmClientFactory llmFactory, DuplicateProperties duplicates) {
        this.mapper = mapper;
        this.llmFactory = llmFactory;
        this.duplicates = duplicates;
    }

    @Override
    public void run(ApplicationArguments args) {
        String mode = option(args, "mode", MODE_REPLAY);
        Path catalogPath = Path.of(option(args, "catalog", "catalog/field_catalog.json"));
        List<Path> docFolders = Arrays.stream(option(args, "docs", "documents,documents/stretch").split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).map(Path::of).toList();
        Path fixtures = Path.of(option(args, "fixtures", "fixtures"));
        Path out = Path.of(option(args, "out", "out"));
        String only = option(args, "only", "");

        Catalog catalog = new CatalogLoader(mapper).load(catalogPath);
        LlmClient llm = switch (mode) {
            case MODE_LIVE -> llmFactory.recordingLiveClient(fixtures);
            case MODE_REPLAY -> llmFactory.replayClient(fixtures);
            default -> throw new IllegalArgumentException("--mode must be live or replay, got " + mode);
        };

        List<SourceDocument> all = SourceDocument.scan(docFolders);
        List<SourceDocument> docs = all;
        if (!only.isBlank()) {
            Set<String> wanted = Set.of(only.split(","));
            docs = all.stream().filter(d -> wanted.contains(d.id())).toList();
        }
        log.info("Mode {}, model {}, catalog {} v{}, {} document(s)", mode, llm.modelId(), catalogPath, catalog.version(), docs.size());

        Pipeline pipeline = new Pipeline(catalog, llm, mapper);
        List<Pipeline.Failure> failures = pipeline.run(docs, out);
        DuplicateFinder.Result dupes = pipeline.writeDuplicates(all, out, duplicates.finder(catalog));
        log.info("Duplicate groups: {}", dupes.groups().stream().map(DuplicateFinder.Group::documentIds).toList());
        if (!failures.isEmpty()) {
            failures.forEach(f -> log.error("Not processed: {}: {}", f.documentId(), f.reason()));
            exitCode = 1;
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }

    private static String option(ApplicationArguments args, String name, String fallback) {
        List<String> values = args.getOptionValues(name);
        return values == null || values.isEmpty() ? fallback : values.get(0);
    }
}
