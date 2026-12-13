package dev.caseintake.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Reads the catalog file and rejects a catalog the pipeline could not honour. */
public final class CatalogLoader {

    private final ObjectMapper mapper;

    public CatalogLoader(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Catalog load(Path path) {
        try {
            Catalog catalog = mapper.readValue(path.toFile(), Catalog.class);
            check(catalog);
            return catalog;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read catalog " + path, e);
        }
    }

    private static void check(Catalog catalog) {
        Set<String> sectionIds = new HashSet<>();
        catalog.sections().forEach(s -> sectionIds.add(s.id()));
        Set<String> seen = new HashSet<>();
        for (Catalog.FieldDef f : catalog.fields()) {
            require(f.id() != null && !f.id().isBlank(), "a field has no id");
            require(seen.add(f.id()), "duplicate field id " + f.id());
            require(f.type() != null, "field " + f.id() + " has no type");
            require(sectionIds.contains(f.section()), "field " + f.id() + " names unknown section " + f.section());
            require(!f.type().hasOptions() || !f.options().isEmpty(), "field " + f.id() + " is " + f.type().jsonName() + " but has no options");
        }
        require(!catalog.confidenceLevels().isEmpty(), "catalog has no confidence_levels");
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new IllegalStateException("Invalid catalog: " + message);
        }
    }
}
