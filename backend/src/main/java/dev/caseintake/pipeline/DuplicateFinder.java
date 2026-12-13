package dev.caseintake.pipeline;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.extraction.ExtractionOutput;
import dev.caseintake.extraction.ExtractionOutput.CaseResult;
import dev.caseintake.extraction.ExtractionOutput.FieldResult;
import dev.caseintake.extraction.Status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Finds documents that describe the same case, from the extracted values only (no model call, so replay
 * reproduces it). Two cases are the same case when
 * <ul>
 *   <li>no field in the identity sections (configured; the patient section) has two different extracted values,</li>
 *   <li>at least {@code minAgreeing} fields have the same extracted value in both, and</li>
 *   <li>agreements make up at least {@code minAgreementShare} of the fields extracted in both.</li>
 * </ul>
 * Sharing a drug and a reaction is not enough: a different patient disagrees on an identity field.
 */
public final class DuplicateFinder {

    private final Catalog catalog;
    private final Set<String> identitySections;
    private final int minAgreeing;
    private final double minAgreementShare;

    public DuplicateFinder(Catalog catalog, Set<String> identitySections, int minAgreeing, double minAgreementShare) {
        this.catalog = catalog;
        this.identitySections = identitySections;
        this.minAgreeing = minAgreeing;
        this.minAgreementShare = minAgreementShare;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Group(@JsonProperty("document_ids") List<String> documentIds, String confidence, String reason) {
    }

    public record Result(List<Group> groups) {
    }

    public Result find(List<ExtractionOutput> outputs) {
        List<Group> groups = new ArrayList<>();
        List<ExtractionOutput> sorted = outputs.stream().sorted(Comparator.comparing(ExtractionOutput::documentId)).toList();
        for (int i = 0; i < sorted.size(); i++) {
            for (int j = i + 1; j < sorted.size(); j++) {
                for (CaseResult a : sorted.get(i).cases()) {
                    for (CaseResult b : sorted.get(j).cases()) {
                        Comparison c = compare(a, b);
                        if (c.isDuplicate()) {
                            groups.add(new Group(List.of(sorted.get(i).documentId(), sorted.get(j).documentId()),
                                    c.agreeing.size() >= minAgreeing * 2 ? "high" : "medium", c.reason(a, b)));
                        }
                    }
                }
            }
        }
        return new Result(merge(groups));
    }

    private final class Comparison {
        final List<String> agreeing = new ArrayList<>();
        final List<String> differing = new ArrayList<>();
        boolean identityDiffers;

        boolean isDuplicate() {
            int both = agreeing.size() + differing.size();
            return !identityDiffers && agreeing.size() >= minAgreeing && both > 0 && (double) agreeing.size() / both >= minAgreementShare;
        }

        String reason(CaseResult a, CaseResult b) {
            return "'" + a.label() + "' and '" + b.label() + "': " + agreeing.size() + " of " + (agreeing.size() + differing.size())
                    + " fields extracted in both agree (" + String.join(", ", agreeing) + ")"
                    + (differing.isEmpty() ? "" : "; differ: " + String.join(", ", differing));
        }
    }

    private Comparison compare(CaseResult a, CaseResult b) {
        Comparison c = new Comparison();
        for (Catalog.FieldDef f : catalog.fields()) {
            FieldResult fa = a.fields().get(f.id());
            FieldResult fb = b.fields().get(f.id());
            if (!extracted(fa) || !extracted(fb)) {
                continue;
            }
            if (canonical(fa.value()).equals(canonical(fb.value()))) {
                c.agreeing.add(f.label());
            } else {
                c.differing.add(f.label());
                if (identitySections.contains(f.section())) {
                    c.identityDiffers = true;
                }
            }
        }
        return c;
    }

    private static boolean extracted(FieldResult r) {
        return r != null && r.status() == Status.EXTRACTED && r.value() != null;
    }

    /** Order-insensitive, case-insensitive form of a value; numbers compare numerically. */
    private static String canonical(JsonNode v) {
        if (v.isNumber()) {
            return new BigDecimal(v.asText()).stripTrailingZeros().toPlainString();
        }
        if (v.isArray()) {
            Set<String> items = new TreeSet<>();
            v.forEach(item -> items.add(canonical(item)));
            return items.toString();
        }
        return v.asText().trim().toLowerCase(Locale.ROOT);
    }

    /** Pairs that share a document become one group. */
    private static List<Group> merge(List<Group> pairs) {
        List<Group> out = new ArrayList<>();
        for (Group p : pairs) {
            Group target = out.stream().filter(g -> g.documentIds().stream().anyMatch(p.documentIds()::contains)).findFirst().orElse(null);
            if (target == null) {
                out.add(p);
            } else {
                TreeSet<String> ids = new TreeSet<>(target.documentIds());
                ids.addAll(p.documentIds());
                out.set(out.indexOf(target), new Group(List.copyOf(ids), "medium", target.reason() + " | " + p.reason()));
            }
        }
        return out;
    }
}
