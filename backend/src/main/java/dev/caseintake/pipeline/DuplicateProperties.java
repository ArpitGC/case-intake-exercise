package dev.caseintake.pipeline;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Set;

/**
 * Duplicate detection rules (see {@link DuplicateFinder}).
 *
 * @param identitySections catalog section ids whose fields identify the patient; any disagreement there means a different case
 * @param minAgreeing      fields that must agree
 * @param minAgreementShare share of the fields extracted in both documents that must agree
 */
@ConfigurationProperties(prefix = "duplicates")
public record DuplicateProperties(Set<String> identitySections, int minAgreeing, double minAgreementShare) {

    public DuplicateFinder finder(dev.caseintake.catalog.Catalog catalog) {
        return new DuplicateFinder(catalog, identitySections, minAgreeing, minAgreementShare);
    }
}
