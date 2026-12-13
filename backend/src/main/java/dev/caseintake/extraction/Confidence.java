package dev.caseintake.extraction;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Optional;

public enum Confidence {
    HIGH("high"),
    MEDIUM("medium"),
    LOW("low");

    private final String jsonName;

    Confidence(String jsonName) {
        this.jsonName = jsonName;
    }

    @JsonValue
    public String jsonName() {
        return jsonName;
    }

    @JsonCreator
    public static Confidence fromJson(String name) {
        return parse(name).orElseThrow(() -> new IllegalArgumentException("Unknown confidence: " + name));
    }

    public static Optional<Confidence> parse(String name) {
        return Arrays.stream(values()).filter(c -> c.jsonName.equalsIgnoreCase(name == null ? "" : name.trim())).findFirst();
    }
}
