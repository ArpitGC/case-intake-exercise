package dev.caseintake.catalog;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/** The value types a catalog field can have. A new catalog field must use one of these. */
public enum FieldType {
    STRING("string"),
    INTEGER("integer"),
    NUMBER("number"),
    DATE("date"),
    CODED("coded"),
    CODED_MULTI("coded_multi"),
    STRING_LIST("string_list");

    private final String jsonName;

    FieldType(String jsonName) {
        this.jsonName = jsonName;
    }

    @JsonValue
    public String jsonName() {
        return jsonName;
    }

    @JsonCreator
    public static FieldType fromJson(String name) {
        return Arrays.stream(values())
                .filter(t -> t.jsonName.equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown field type in catalog: " + name));
    }

    public boolean hasOptions() {
        return this == CODED || this == CODED_MULTI;
    }

    public boolean isList() {
        return this == CODED_MULTI || this == STRING_LIST;
    }
}
