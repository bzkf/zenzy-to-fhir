package io.github.bzkf.zenzytofhir.mappings.config;

import java.nio.file.Path;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zenzy-to-fhir")
public record ZenzyToFhirConfig(String version, Mappings mappings) {
  public record Mappings(Provenance provenance, Units units) {}

  public record Provenance(boolean enabled) {}

  /**
   * @param extraPaths CSV files of further dose unit mappings, in the format of the bundled {@code
   *     mappings/units.csv}; their rows override the bundled ones, later files the earlier
   */
  public record Units(List<Path> extraPaths) {}
}
