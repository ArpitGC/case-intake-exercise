package dev.caseintake.extraction;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One output file, out/&lt;document_id&gt;.json, in the format of schema/extraction.schema.json. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"document_id", "catalog_version", "model", "flags", "cases"})
public record ExtractionOutput(
        @JsonProperty("document_id") String documentId,
        @JsonProperty("catalog_version") String catalogVersion,
        String model,
        List<String> flags,
        List<CaseResult> cases) {

    public ExtractionOutput {
        flags = flags == null ? List.of() : List.copyOf(flags);
        cases = cases == null ? List.of() : List.copyOf(cases);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonPropertyOrder({"case_index", "label", "fields"})
    public record CaseResult(
            @JsonProperty("case_index") int caseIndex,
            String label,
            Map<String, FieldResult> fields) {

        public CaseResult {
            fields = fields == null ? Map.of() : new LinkedHashMap<>(fields);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonPropertyOrder({"status", "value", "confidence", "provenance", "note"})
    public record FieldResult(
            Status status,
            JsonNode value,
            Confidence confidence,
            List<Provenance> provenance,
            String note) {

        public static FieldResult unknown(String note) {
            return new FieldResult(Status.UNKNOWN, null, null, null, note);
        }

        public static FieldResult conflict(String note) {
            return new FieldResult(Status.CONFLICT, null, null, null, note);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonPropertyOrder({"quote", "start", "end", "page"})
    public record Provenance(String quote, int start, int end, Integer page) {
    }
}
