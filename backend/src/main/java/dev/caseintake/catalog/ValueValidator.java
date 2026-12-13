package dev.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Checks a value against its catalog field: type, options, and the validation keys (pattern, min, max).
 * <p>
 * It normalises only what is unambiguous: surrounding whitespace, a number sent as a numeric string,
 * an option code in the wrong case, a repeated list item. Anything else is rejected with a reason;
 * the caller turns a rejected value into {@code unknown}, never into a guess.
 */
public final class ValueValidator {

    /** In a coded_multi field, this option code means "no criterion applies" and must stand alone. */
    public static final String EXCLUSIVE_OPTION_CODE = "none";

    private static final Pattern ISO_DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    public sealed interface Result permits Valid, Invalid {
    }

    public record Valid(JsonNode value) implements Result {
    }

    public record Invalid(String reason) implements Result {
    }

    public Result check(Catalog.FieldDef field, JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return new Invalid("no value");
        }
        return switch (field.type()) {
            case STRING -> checkString(field, value);
            case INTEGER, NUMBER -> checkNumber(field, value);
            case DATE -> checkDate(value);
            case CODED -> checkCoded(field, value);
            case CODED_MULTI -> checkCodedMulti(field, value);
            case STRING_LIST -> checkStringList(value);
        };
    }

    private Result checkString(Catalog.FieldDef field, JsonNode value) {
        if (!value.isTextual()) {
            return new Invalid("string expected, got " + value.getNodeType());
        }
        String s = value.asText().trim();
        if (s.isEmpty()) {
            return new Invalid("empty string");
        }
        String pattern = field.validation() == null ? null : field.validation().pattern();
        if (pattern != null && !Pattern.compile(pattern).matcher(s).find()) {
            return new Invalid("'" + s + "' does not match pattern " + pattern);
        }
        return new Valid(NODES.textNode(s));
    }

    private Result checkNumber(Catalog.FieldDef field, JsonNode value) {
        BigDecimal number;
        if (value.isNumber()) {
            number = value.decimalValue();
        } else if (value.isTextual()) {
            try {
                number = new BigDecimal(value.asText().trim());
            } catch (NumberFormatException e) {
                return new Invalid("number expected, got '" + value.asText() + "'");
            }
        } else {
            return new Invalid("number expected, got " + value.getNodeType());
        }
        boolean integral = number.stripTrailingZeros().scale() <= 0;
        if (field.type() == FieldType.INTEGER && !integral) {
            return new Invalid("integer expected, got " + number.toPlainString());
        }
        Catalog.Validation v = field.validation();
        if (v != null && v.min() != null && number.doubleValue() < v.min()) {
            return new Invalid(number.toPlainString() + " is below min " + v.min());
        }
        if (v != null && v.max() != null && number.doubleValue() > v.max()) {
            return new Invalid(number.toPlainString() + " is above max " + v.max());
        }
        if (integral) {
            return new Valid(NODES.numberNode(number.longValueExact()));
        }
        return new Valid(NODES.numberNode(number.doubleValue()));
    }

    private Result checkDate(JsonNode value) {
        if (!value.isTextual() || !ISO_DATE.matcher(value.asText().trim()).matches()) {
            return new Invalid("ISO date YYYY-MM-DD expected, got " + value);
        }
        String s = value.asText().trim();
        try {
            LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            return new Invalid("'" + s + "' is not a calendar date");
        }
        return new Valid(NODES.textNode(s));
    }

    private Result checkCoded(Catalog.FieldDef field, JsonNode value) {
        if (!value.isTextual()) {
            return new Invalid("option code expected, got " + value.getNodeType());
        }
        return matchCode(field.optionCodes(), value.asText())
                .<Result>map(code -> new Valid(NODES.textNode(code)))
                .orElseGet(() -> new Invalid("'" + value.asText() + "' is not one of " + field.optionCodes()));
    }

    private Result checkCodedMulti(Catalog.FieldDef field, JsonNode value) {
        if (!value.isArray() || value.isEmpty()) {
            return new Invalid("non-empty list of option codes expected");
        }
        Set<String> codes = new LinkedHashSet<>();
        for (JsonNode item : value) {
            Optional<String> code = item.isTextual() ? matchCode(field.optionCodes(), item.asText()) : Optional.empty();
            if (code.isEmpty()) {
                return new Invalid("'" + item.asText() + "' is not one of " + field.optionCodes());
            }
            codes.add(code.get());
        }
        if (codes.contains(EXCLUSIVE_OPTION_CODE) && codes.size() > 1) {
            return new Invalid("'" + EXCLUSIVE_OPTION_CODE + "' must stand alone, got " + codes);
        }
        ArrayNode out = NODES.arrayNode();
        codes.forEach(out::add);
        return new Valid(out);
    }

    private Result checkStringList(JsonNode value) {
        if (!value.isArray()) {
            return new Invalid("list of strings expected, got " + value.getNodeType());
        }
        Set<String> items = new LinkedHashSet<>();
        for (JsonNode item : value) {
            if (!item.isTextual()) {
                return new Invalid("list of strings expected, found " + item.getNodeType());
            }
            String s = item.asText().trim();
            if (!s.isEmpty()) {
                items.add(s);
            }
        }
        ArrayNode out = NODES.arrayNode();
        items.forEach(out::add);
        return new Valid(out);
    }

    private static Optional<String> matchCode(List<String> codes, String candidate) {
        String c = candidate.trim();
        return codes.stream().filter(code -> code.equals(c)).findFirst()
                .or(() -> codes.stream().filter(code -> code.equalsIgnoreCase(c)).findFirst());
    }
}
