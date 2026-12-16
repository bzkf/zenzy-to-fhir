package io.github.bzkf.zenzytofhir.mappings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.uhn.fhir.context.FhirContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.bzkf.zenzytofhir.FhirScrubbers;
import io.github.bzkf.zenzytofhir.ProfileTestConfig;
import io.github.bzkf.zenzytofhir.mappings.config.ZenzyToFhirConfig;
import io.github.bzkf.zenzytofhir.models.ZenzyTherapie;
import io.github.dizuker.tofhir.config.ToFhirAutoConfiguration;
import java.io.IOException;
import org.approvaltests.Approvals;
import org.hl7.fhir.r4.model.Medication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;

@SpringBootTest(
    classes = {
      ToFhirAutoConfiguration.class,
      FhirProperties.class,
      ProfileTestConfig.class,
    },
    properties = {
      "zenzy-to-fhir.version=1.0.0-test",
      "zenzy-to-fhir.mappings.provenance.enabled=false",
      "zenzy-to-fhir.mappings.wirkstoff.extra-path=src/test/resources/fixtures/wirkstoffe-extra.csv",
      "zenzy-to-fhir.mappings.units.extra-paths=src/test/resources/fixtures/units-extra.csv"
    })
@ComponentScan(basePackages = "io.github.bzkf.zenzytofhir.mappings")
@EnableConfigurationProperties(ZenzyToFhirConfig.class)
class ZenzyTherapieToFhirBundleMapperTest {
  private static final FhirContext fhirContext = FhirContext.forR4();

  @Autowired private ZenzyTherapieToFhirBundleMapper sut;

  @ParameterizedTest
  @CsvSource({
    "therapie-1.json",
    "therapie-2.json",
    "therapie-3.json",
    "therapie-4.json",
    "therapie-5.json",
    "therapie-10.json",
    "therapie-11.json",
    "therapie-12.json",
    "therapie-13.json",
    "therapie-14.json",
    // DOSISEINHEIT "mmol", which only the extra unit mappings know
    "therapie-15.json",
  })
  void map_withGivenZenzyTherapieRecord_shouldCreateExpectedFhirBundle(String sourceFile)
      throws IOException {
    final var recordStream = this.getClass().getClassLoader().getResource("fixtures/" + sourceFile);
    var mapper =
        new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(DeserializationFeature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS);
    final var record = mapper.readValue(recordStream.openStream(), ZenzyTherapie.class);

    var mapped = sut.map(record);

    var fhirParser = fhirContext.newJsonParser().setPrettyPrint(true);
    var fhirJson = fhirParser.encodeResourceToString(mapped.get());
    Approvals.verify(
        fhirJson,
        Approvals.NAMES
            .withParameters(sourceFile)
            .withScrubber(FhirScrubbers.PROFILE_VERSION)
            .forFile()
            .withExtension(".fhir.json"));
  }

  @ParameterizedTest
  @CsvSource({
    // no Herstellungs-ID: ordered, but not yet prepared
    "therapie-6.json",
    "therapie-9.json",
  })
  void map_withUnmappableZenzyTherapieRecord_shouldNotCreateBundle(String sourceFile)
      throws IOException {
    final var recordStream = this.getClass().getClassLoader().getResource("fixtures/" + sourceFile);
    var mapper =
        new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(DeserializationFeature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS);
    final var record = mapper.readValue(recordStream.openStream(), ZenzyTherapie.class);

    var mapped = sut.map(record);

    assertTrue(mapped.isEmpty());
  }

  @Test
  void map_withDosisUnitWithoutUcumMapping_shouldThrow() throws IOException {
    final var recordStream =
        this.getClass().getClassLoader().getResource("fixtures/therapie-16.json");
    var mapper =
        new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(DeserializationFeature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS);
    final var record = mapper.readValue(recordStream.openStream(), ZenzyTherapie.class);

    assertThatThrownBy(() -> sut.map(record))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Ampullen");
  }

  @Test
  void map_withTraegerloesungButNoGesamtvolumen_shouldKeepItWithoutStrength() throws IOException {
    final var recordStream =
        this.getClass().getClassLoader().getResource("fixtures/therapie-17.json");
    var mapper =
        new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(DeserializationFeature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS);
    final var record = mapper.readValue(recordStream.openStream(), ZenzyTherapie.class);

    var bundle = sut.map(record).orElseThrow();

    var traegerloesung =
        bundle.getEntry().stream()
            .map(e -> e.getResource())
            .filter(Medication.class::isInstance)
            .map(Medication.class::cast)
            .filter(m -> "therapie-medication-id".equals(lastPathSegment(m)))
            .findFirst()
            .orElseThrow()
            .getIngredient()
            .stream()
            .filter(i -> !i.getIsActive())
            .findFirst()
            .orElseThrow();
    assertThat(traegerloesung.getItemReference().getDisplay()).isEqualTo("Glucose 5%");
    assertThat(traegerloesung.hasStrength()).isFalse();
  }

  private static String lastPathSegment(Medication medication) {
    var system = medication.getIdentifierFirstRep().getSystem();
    return system.substring(system.lastIndexOf('/') + 1);
  }
}
