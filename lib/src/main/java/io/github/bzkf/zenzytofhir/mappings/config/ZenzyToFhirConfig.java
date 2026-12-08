package io.github.bzkf.zenzytofhir.mappings.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param version overrides the version the provenance Device reports, which defaults to the
 *     Implementation-Version of the library jar's manifest
 * @param mappings the mapping settings
 */
@ConfigurationProperties(prefix = "zenzy-to-fhir")
public record ZenzyToFhirConfig(String version, Mappings mappings) {
  public record Mappings(Provenance provenance) {}

  public record Provenance(boolean enabled) {}
}
