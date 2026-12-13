package dev.caseintake.pipeline;

import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.caseintake.TestRepo;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.catalog.FieldType;
import dev.caseintake.extraction.Confidence;
import dev.caseintake.extraction.ExtractionOutput;
import dev.caseintake.extraction.ExtractionOutput.FieldResult;
import dev.caseintake.extraction.QuoteLocator;
import dev.caseintake.extraction.Status;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Uses a synthetic catalog, so no field id of the committed catalog appears in test code either. */
class ExtractionAssemblerTest {

    private static final String DOC = "Patient initials: QX. Age 61. Sex unclear. Took the drug 2 tablets.";

    private static final Catalog CATALOG = new Catalog("t1", null, Map.of(), List.of("high", "medium", "low"),
            List.of(new Catalog.Section("s", "S")),
            List.of(
                    new Catalog.FieldDef("code", "Code", "s", FieldType.STRING, List.of(), new Catalog.Validation("^[A-Z]{2}$", null, null), null),
                    new Catalog.FieldDef("age", "Age", "s", FieldType.INTEGER, List.of(), new Catalog.Validation(null, 0.0, 120.0), null),
                    new Catalog.FieldDef("kind", "Kind", "s", FieldType.CODED, List.of(new Catalog.Option("a", "A")), null, null),
                    new Catalog.FieldDef("added_later", "Added later", "s", FieldType.STRING, List.of(), null, null)));

    private final ExtractionAssembler assembler = new ExtractionAssembler(CATALOG, TestRepo.MAPPER);

    private ExtractionOutput assemble(String answer) {
        return assembler.assemble("X1", DOC, "test/model", answer);
    }

    @Test
    void groundsExtractedValuesAndComputesPositions() {
        ExtractionOutput out = assemble("""
                {"flags":[], "cases":[{"label":"QX","fields":{
                  "code":{"status":"extracted","value":"QX","confidence":"high","quotes":["initials: QX"]},
                  "age":{"status":"extracted","value":61,"confidence":"high","quotes":["Age 61"]},
                  "kind":{"status":"unknown"}
                }}]}""");
        FieldResult code = out.cases().get(0).fields().get("code");
        assertThat(code.status()).isEqualTo(Status.EXTRACTED);
        var p = code.provenance().get(0);
        assertThat(DOC.substring(p.start(), p.end())).isEqualTo("initials: QX");
        assertThat(out.model()).isEqualTo("test/model");
        assertThat(out.catalogVersion()).isEqualTo("t1");
    }

    @Test
    void everyCatalogFieldAppearsAndUncoveredOnesAreUnknownWithANote() {
        ExtractionOutput out = assemble("""
                {"cases":[{"fields":{"code":{"status":"unknown"}}}]}""");
        Map<String, FieldResult> fields = out.cases().get(0).fields();
        assertThat(fields.keySet()).containsExactly("code", "age", "kind", "added_later");
        assertThat(fields.get("added_later").status()).isEqualTo(Status.UNKNOWN);
        assertThat(fields.get("added_later").note()).isEqualTo(ExtractionAssembler.NOTE_NOT_IN_ANSWER);
        assertThat(out.cases().get(0).label()).isEqualTo("Case 1");
    }

    @Test
    void valueFailingTheCatalogBecomesUnknownWithTheReason() {
        ExtractionOutput out = assemble("""
                {"cases":[{"fields":{
                  "code":{"status":"extracted","value":"Q.X.","confidence":"high","quotes":["QX"]},
                  "kind":{"status":"extracted","value":"b","confidence":"high","quotes":["Sex unclear"]}
                }}]}""");
        FieldResult code = out.cases().get(0).fields().get("code");
        assertThat(code.status()).isEqualTo(Status.UNKNOWN);
        assertThat(code.value()).isNull();
        assertThat(code.note()).contains("pattern");
        assertThat(out.cases().get(0).fields().get("kind").note()).contains("not one of");
    }

    @Test
    void valueWithoutAFindableQuoteIsNotExtracted() {
        ExtractionOutput out = assemble("""
                {"cases":[{"fields":{
                  "age":{"status":"extracted","value":61,"confidence":"high","quotes":["aged sixty-one"]}
                }}]}""");
        FieldResult age = out.cases().get(0).fields().get("age");
        assertThat(age.status()).isEqualTo(Status.UNKNOWN);
        assertThat(age.note()).contains("no quote found");
    }

    @Test
    void conflictKeepsCandidatesAndNoValue() {
        ExtractionOutput out = assemble("""
                {"cases":[{"fields":{
                  "age":{"status":"conflict","value":61,"note":"61 and 16"}
                }}]}""");
        FieldResult age = out.cases().get(0).fields().get("age");
        assertThat(age.status()).isEqualTo(Status.CONFLICT);
        assertThat(age.value()).isNull();
        assertThat(age.note()).isEqualTo("61 and 16");
    }

    @Test
    void missingConfidenceIsLowAndSaysSo() {
        ExtractionOutput out = assemble("""
                {"cases":[{"fields":{"age":{"status":"extracted","value":"61","quotes":["Age 61"]}}}]}""");
        FieldResult age = out.cases().get(0).fields().get("age");
        assertThat(age.confidence()).isEqualTo(Confidence.LOW);
        assertThat(age.note()).contains("no valid confidence");
        assertThat(age.value().asInt()).isEqualTo(61);
    }

    @Test
    void noCasesAndFlagsPassThrough() {
        ExtractionOutput out = assemble("```json\n{\"flags\":[\"no_adverse_event\",\"no_adverse_event\"],\"cases\":[]}\n```");
        assertThat(out.cases()).isEmpty();
        assertThat(out.flags()).containsExactly("no_adverse_event");
    }

    @Test
    void aTooShortQuoteBorrowsTheCaseQuoteThatContainsIt() {
        ExtractionOutput out = assemble("""
                {"cases":[{"fields":{
                  "age":{"status":"extracted","value":61,"confidence":"high","quotes":["Age 61"]},
                  "code":{"status":"extracted","value":"QX","confidence":"high","quotes":["QX"]}
                }}]}""");
        FieldResult code = out.cases().get(0).fields().get("code");
        assertThat(code.status()).isEqualTo(Status.UNKNOWN);
        QuoteLocator loc = new QuoteLocator("took metformin 1000 mg and 40 mg of X; also 500 mg capsules; mgso4 given");
        assertThat(ExtractionAssembler.widenShortQuote("mg", List.of("metformin 1000 mg", "40 mg", "mg"), loc)).isEqualTo("40 mg");
        assertThat(ExtractionAssembler.widenShortQuote("mg", List.of("500"), loc)).isEqualTo("500 mg");
        assertThat(ExtractionAssembler.widenShortQuote("mg", List.of("mgso4 given"), loc)).isEqualTo("mg");
        assertThat(ExtractionAssembler.widenShortQuote("Age 61", List.of(), loc)).isEqualTo("Age 61");
    }

    @Test
    void invalidAnswerFailsLoudly() {
        assertThatThrownBy(() -> assemble("not json")).isInstanceOf(ExtractionException.class);
        assertThatThrownBy(() -> assemble("[1,2]")).isInstanceOf(ExtractionException.class);
    }

    @Test
    void outputSerialisesToTheSchemaShape() throws Exception {
        ExtractionOutput out = assemble("""
                {"cases":[{"fields":{"age":{"status":"extracted","value":61,"confidence":"medium","quotes":["Age 61"]}}}]}""");
        ObjectNode json = TestRepo.MAPPER.valueToTree(out);
        assertThat(json.fieldNames()).toIterable().containsExactly("document_id", "catalog_version", "model", "flags", "cases");
        assertThat(json.at("/cases/0/case_index").asInt()).isZero();
        assertThat(json.at("/cases/0/fields/age/confidence").asText()).isEqualTo("medium");
        assertThat(json.at("/cases/0/fields/kind").has("value")).isFalse();
    }
}
