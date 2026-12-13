package dev.caseintake.pipeline;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.extraction.ExtractionOutput;
import dev.caseintake.llm.LlmClient;
import dev.caseintake.llm.LlmException;
import dev.caseintake.llm.LlmRequest;
import dev.caseintake.llm.LlmResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Runs extraction over a set of documents and writes out/&lt;DOCUMENT_ID&gt;.json for each. */
public final class Pipeline {

    public static final String FLAG_UNSUPPORTED_FORMAT = "unsupported_format";
    public static final String DUPLICATES_FILE = "duplicates.json";
    private static final Logger log = LoggerFactory.getLogger(Pipeline.class);

    private final Catalog catalog;
    private final LlmClient llm;
    private final ObjectMapper mapper;
    private final PromptBuilder prompts;
    private final ExtractionAssembler assembler;

    public Pipeline(Catalog catalog, LlmClient llm, ObjectMapper mapper) {
        this.catalog = catalog;
        this.llm = llm;
        this.mapper = mapper;
        this.prompts = new PromptBuilder(catalog);
        this.assembler = new ExtractionAssembler(catalog, mapper);
    }

    public record Failure(String documentId, String reason) {
    }

    /** Processes every document; returns the documents that failed. Failed documents get no output file. */
    public List<Failure> run(List<SourceDocument> documents, Path outDir) {
        List<Failure> failures = new ArrayList<>();
        for (SourceDocument doc : documents) {
            try {
                ExtractionOutput output = process(doc);
                write(output, outDir);
                log.info("{}: {} case(s), flags {}", doc.id(), output.cases().size(), output.flags());
            } catch (ExtractionException | LlmException e) {
                log.error("{}: FAILED: {}", doc.id(), e.getMessage());
                failures.add(new Failure(doc.id(), e.getMessage()));
            }
        }
        return failures;
    }

    public ExtractionOutput process(SourceDocument doc) {
        if (!doc.hasText()) {
            return new ExtractionOutput(doc.id(), catalog.version(), null, List.of(FLAG_UNSUPPORTED_FORMAT), List.of());
        }
        String text = doc.readText();
        LlmRequest request = prompts.build(doc.id(), text);
        LlmResponse response = llm.complete(request);
        return assembler.assemble(doc.id(), text, response.modelId(), response.text());
    }

    /**
     * Writes out/duplicates.json from the outputs already in outDir for the given documents.
     * Reads the files rather than the run's results, so a run over a subset (--only) still compares every document.
     */
    public DuplicateFinder.Result writeDuplicates(List<SourceDocument> documents, Path outDir, DuplicateFinder finder) {
        List<ExtractionOutput> outputs = new ArrayList<>();
        for (SourceDocument doc : documents) {
            Path f = outDir.resolve(doc.id() + ".json");
            if (Files.exists(f)) {
                try {
                    outputs.add(mapper.readValue(f.toFile(), ExtractionOutput.class));
                } catch (IOException e) {
                    throw new UncheckedIOException("Cannot read " + f, e);
                }
            }
        }
        DuplicateFinder.Result result = finder.find(outputs);
        try {
            Files.writeString(outDir.resolve(DUPLICATES_FILE), dev.caseintake.extraction.PrettyJson.writer(mapper).writeValueAsString(result) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + DUPLICATES_FILE, e);
        }
        return result;
    }

    private void write(ExtractionOutput output, Path outDir) {
        try {
            Files.createDirectories(outDir);
            String json = dev.caseintake.extraction.PrettyJson.writer(mapper).writeValueAsString(output);
            Files.writeString(outDir.resolve(output.documentId() + ".json"), json + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write output for " + output.documentId(), e);
        }
    }
}
