package dev.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Uses synthetic fields, so the tests do not depend on any field id of the committed catalog. */
class ValueValidatorTest {

    private static final JsonNodeFactory N = JsonNodeFactory.instance;
    private final ValueValidator validator = new ValueValidator();

    private static Catalog.FieldDef field(FieldType type, Catalog.Validation v, String... codes) {
        List<Catalog.Option> options = java.util.Arrays.stream(codes).map(c -> new Catalog.Option(c, c)).toList();
        return new Catalog.FieldDef("f", "F", "s", type, options, v, null);
    }

    private JsonNode valid(Catalog.FieldDef f, JsonNode value) {
        ValueValidator.Result r = validator.check(f, value);
        assertThat(r).as("expected valid: %s", value).isInstanceOf(ValueValidator.Valid.class);
        return ((ValueValidator.Valid) r).value();
    }

    private String invalid(Catalog.FieldDef f, JsonNode value) {
        ValueValidator.Result r = validator.check(f, value);
        assertThat(r).as("expected invalid: %s", value).isInstanceOf(ValueValidator.Invalid.class);
        return ((ValueValidator.Invalid) r).reason();
    }

    @Test
    void stringPattern() {
        Catalog.FieldDef f = field(FieldType.STRING, new Catalog.Validation("^[A-Z]{1,4}$", null, null));
        assertThat(valid(f, N.textNode(" MK ")).asText()).isEqualTo("MK");
        assertThat(invalid(f, N.textNode("M.K."))).contains("pattern");
        assertThat(invalid(f, N.numberNode(5))).contains("string expected");
    }

    @Test
    void integerRangeAndNumericStrings() {
        Catalog.FieldDef f = field(FieldType.INTEGER, new Catalog.Validation(null, 0.0, 120.0));
        assertThat(valid(f, N.numberNode(54)).asLong()).isEqualTo(54);
        assertThat(valid(f, N.textNode("54")).asLong()).isEqualTo(54);
        assertThat(invalid(f, N.numberNode(54.5))).contains("integer");
        assertThat(invalid(f, N.numberNode(121))).contains("max");
        assertThat(invalid(f, N.numberNode(-1))).contains("min");
        assertThat(invalid(f, N.textNode("about 50"))).contains("number expected");
    }

    @Test
    void numberKeepsFractions() {
        Catalog.FieldDef f = field(FieldType.NUMBER, new Catalog.Validation(null, 0.0, null));
        assertThat(valid(f, N.numberNode(0.25)).asDouble()).isEqualTo(0.25);
        assertThat(valid(f, N.numberNode(500.0)).isIntegralNumber()).isTrue();
    }

    @Test
    void dateMustBeRealIsoDate() {
        Catalog.FieldDef f = field(FieldType.DATE, null);
        assertThat(valid(f, N.textNode("2026-03-04")).asText()).isEqualTo("2026-03-04");
        assertThat(invalid(f, N.textNode("04/03/2026"))).contains("ISO");
        assertThat(invalid(f, N.textNode("2026-02-30"))).contains("calendar");
    }

    @Test
    void codedMatchesOptionsIgnoringCase() {
        Catalog.FieldDef f = field(FieldType.CODED, null, "mg", "mL");
        assertThat(valid(f, N.textNode("ML")).asText()).isEqualTo("mL");
        assertThat(invalid(f, N.textNode("tablet"))).contains("not one of");
    }

    @Test
    void codedMultiNoneStandsAlone() {
        Catalog.FieldDef f = field(FieldType.CODED_MULTI, null, "a", "b", ValueValidator.EXCLUSIVE_OPTION_CODE);
        assertThat(valid(f, N.arrayNode().add("a").add("b").add("a"))).hasSize(2);
        assertThat(invalid(f, N.arrayNode())).contains("non-empty");
        assertThat(invalid(f, N.arrayNode().add("a").add(ValueValidator.EXCLUSIVE_OPTION_CODE))).contains("stand alone");
    }

    @Test
    void stringListMayBeEmpty() {
        Catalog.FieldDef f = field(FieldType.STRING_LIST, null);
        assertThat(valid(f, N.arrayNode())).isEmpty();
        assertThat(valid(f, N.arrayNode().add(" rash ").add("rash"))).hasSize(1);
        assertThat(invalid(f, N.textNode("rash"))).contains("list");
    }

    @Test
    void nullIsNeverValid() {
        assertThat(invalid(field(FieldType.STRING, null), N.nullNode())).isEqualTo("no value");
    }
}
