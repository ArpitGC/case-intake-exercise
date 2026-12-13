package dev.caseintake.pipeline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.caseintake.TestRepo;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.catalog.CatalogLoader;
import dev.caseintake.llm.FixtureStore;
import dev.caseintake.llm.ReplayClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The pipeline replayed from the committed fixtures, offline. */
class ReplayTest {

    private static final List<Path> DOC_FOLDERS = List.of(TestRepo.root().resolve("documents"), TestRepo.root().resolve("documents/stretch"));

    @TempDir
    Path tmp;
    private List<SourceDocument> docs;

    @BeforeEach
    void setUp() {
        docs = SourceDocument.scan(DOC_FOLDERS);
    }

    private List<Pipeline.Failure> replay(Catalog catalog, Path out) {
        ReplayClient client = new ReplayClient(new FixtureStore(TestRepo.root().resolve("fixtures"), TestRepo.MAPPER));
        return new Pipeline(catalog, client, TestRepo.MAPPER).run(docs, out);
    }

    @Test
    void replayReproducesTheCommittedOutputs() throws IOException {
        Path out = tmp.resolve("out");
        assertThat(replay(TestRepo.catalog(), out)).isEmpty();
        // Same rules as application.yml (duplicates.*).
        new Pipeline(TestRepo.catalog(), null, TestRepo.MAPPER)
                .writeDuplicates(docs, out, new DuplicateFinder(TestRepo.catalog(), java.util.Set.of("patient"), 6, 0.7));
        assertThat(TestRepo.MAPPER.readTree(out.resolve(Pipeline.DUPLICATES_FILE).toFile()))
                .isEqualTo(TestRepo.MAPPER.readTree(TestRepo.root().resolve("out/" + Pipeline.DUPLICATES_FILE).toFile()));
        for (SourceDocument doc : docs) {
            JsonNode expected = TestRepo.MAPPER.readTree(TestRepo.root().resolve("out/" + doc.id() + ".json").toFile());
            JsonNode actual = TestRepo.MAPPER.readTree(out.resolve(doc.id() + ".json").toFile());
            assertThat(actual).as(doc.id()).isEqualTo(expected);
        }
    }

    @Test
    void everyExtractedQuoteIsTheTextAtItsPosition() throws IOException {
        for (SourceDocument doc : docs) {
            if (!doc.hasText()) continue;
            String text = doc.readText();
            int[] cps = text.codePoints().toArray();
            JsonNode out = TestRepo.MAPPER.readTree(TestRepo.root().resolve("out/" + doc.id() + ".json").toFile());
            for (JsonNode c : out.path("cases")) {
                for (Iterator<Map.Entry<String, JsonNode>> it = c.path("fields").fields(); it.hasNext(); ) {
                    Map.Entry<String, JsonNode> e = it.next();
                    for (JsonNode p : e.getValue().path("provenance")) {
                        String span = new String(cps, p.path("start").asInt(), p.path("end").asInt() - p.path("start").asInt());
                        assertThat(span).as(doc.id() + " " + e.getKey()).isEqualTo(p.path("quote").asText());
                    }
                }
            }
        }
    }

    @Test
    void aFieldAddedToTheCatalogComesOutUnknownWithANote() throws IOException {
        ObjectNode raw = (ObjectNode) TestRepo.MAPPER.readTree(TestRepo.catalogPath().toFile());
        ArrayNode fields = (ArrayNode) raw.get("fields");
        ObjectNode added = fields.addObject();
        added.put("id", "test_added_field");
        added.put("label", "Added in a test");
        added.put("section", fields.get(0).get("section").asText());
        added.put("type", "string");
        Path catalogFile = tmp.resolve("catalog.json");
        TestRepo.MAPPER.writeValue(catalogFile.toFile(), raw);

        Path out = tmp.resolve("out-added");
        assertThat(replay(new CatalogLoader(TestRepo.MAPPER).load(catalogFile), out)).isEmpty();
        for (SourceDocument doc : docs) {
            for (JsonNode c : TestRepo.MAPPER.readTree(out.resolve(doc.id() + ".json").toFile()).path("cases")) {
                JsonNode f = c.path("fields").path("test_added_field");
                assertThat(f.path("status").asText()).isEqualTo("unknown");
                assertThat(f.path("note").asText()).isEqualTo(ExtractionAssembler.NOTE_NOT_IN_ANSWER);
            }
        }
    }

    @Test
    void aTightenedRuleTurnsRecordedValuesThatNoLongerPassIntoUnknown() throws IOException {
        ObjectNode raw = (ObjectNode) TestRepo.MAPPER.readTree(TestRepo.catalogPath().toFile());
        // Tighten every string field with a pattern to one that nothing can match.
        String tightened = null;
        for (JsonNode f : raw.get("fields")) {
            if (f.has("validation") && f.get("validation").has("pattern")) {
                ((ObjectNode) f.get("validation")).put("pattern", "^IMPOSSIBLE$");
                tightened = f.get("id").asText();
            }
        }
        assertThat(tightened).as("the catalog has a field with a pattern").isNotNull();
        Path catalogFile = tmp.resolve("catalog-tight.json");
        TestRepo.MAPPER.writeValue(catalogFile.toFile(), raw);

        Path out = tmp.resolve("out-tight");
        assertThat(replay(new CatalogLoader(TestRepo.MAPPER).load(catalogFile), out)).isEmpty();
        for (SourceDocument doc : docs) {
            for (JsonNode c : TestRepo.MAPPER.readTree(out.resolve(doc.id() + ".json").toFile()).path("cases")) {
                JsonNode f = c.path("fields").path(tightened);
                assertThat(f.path("status").asText()).isNotEqualTo("extracted");
            }
        }
    }

    @Test
    void noApiKeyIsCommittedInFixturesOrOutputs() throws IOException {
        for (String folder : List.of("fixtures", "out")) {
            try (var files = Files.walk(TestRepo.root().resolve(folder))) {
                for (Path f : files.filter(Files::isRegularFile).toList()) {
                    String s = Files.readString(f);
                    assertThat(s).as(f.toString()).doesNotContainPattern("AIza[0-9A-Za-z_\\-]{20,}");
                    assertThat(s).as(f.toString()).doesNotContainPattern("AQ\\.[0-9A-Za-z_\\-]{20,}");
                    assertThat(s).as(f.toString()).doesNotContainPattern("sk-[A-Za-z0-9_\\-]{20,}");
                    assertThat(s).as(f.toString()).doesNotContainPattern("(?i)x-goog-api-key|authorization: bearer");
                }
            }
        }
    }
}
