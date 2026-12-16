package io.github.bzkf.zenzytofhir.mappings;

import io.github.dizuker.tofhir.config.ToFhirProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Configuration;

@Configuration("zenzyFhirProperties")
@ConfigurationProperties(prefix = "fhir")
@ConfigurationPropertiesScan
public class FhirProperties {
  private FhirSystems systems;
  private ToFhirProperties fhir;

  public FhirProperties(ToFhirProperties fhir) {
    this.fhir = fhir;
  }

  public ToFhirProperties fhir() {
    return fhir;
  }

  public FhirSystems getSystems() {
    return systems;
  }

  public void setSystems(FhirSystems systems) {
    this.systems = systems;
  }

  public record FhirSystems(FhirIdentifiers identifiers) {}

  public record FhirIdentifiers(
      String patientId,
      String therapieMedicationRequestId,
      String therapieMedicationId,
      String therapieWirkstoffMedicationId,
      String therapieTraegerloesungMedicationId,
      String deviceId) {}
}
