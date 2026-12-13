package dev.caseintake.extraction;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Optional;

public enum Status {
    EXTRACTED("extracted"),
    UNKNOWN("unknown"),
    CONFLICT("conflict");

    private final String jsonName;

    Status(String jsonName) {
        this.jsonName = jsonName;
    }

    @JsonValue
    public String jsonName() {
        return jsonName;
    }

    @JsonCreator
    public static Status fromJson(String name) {
        return parse(name).orElseThrow(() -> new IllegalArgumentException("Unknown status: " + name));
    }

    public static Optional<Status> parse(String name) {
        return Arrays.stream(values()).filter(s -> s.jsonName.equalsIgnoreCase(name == null ? "" : name.trim())).findFirst();
    }
}
