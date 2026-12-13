package dev.caseintake;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.catalog.CatalogLoader;

import java.nio.file.Path;

/** The committed repository data the tests run against. Set by Maven (surefire) as repo.root. */
public final class TestRepo {

    public static final ObjectMapper MAPPER = new ObjectMapper();

    private TestRepo() {
    }

    public static Path root() {
        return Path.of(System.getProperty("repo.root", "..")).toAbsolutePath().normalize();
    }

    public static Path catalogPath() {
        return root().resolve("catalog/field_catalog.json");
    }

    public static Catalog catalog() {
        return new CatalogLoader(MAPPER).load(catalogPath());
    }
}
