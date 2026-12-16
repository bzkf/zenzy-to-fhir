package io.github.bzkf.zenzytofhir.xlsx;

import static org.assertj.core.api.Assertions.assertThat;

import ca.uhn.fhir.context.FhirContext;
import io.github.bzkf.zenzytofhir.FhirScrubbers;
import io.github.bzkf.zenzytofhir.ProfileTestConfig;
import io.github.bzkf.zenzytofhir.mappings.FhirProperties;
import io.github.bzkf.zenzytofhir.mappings.ZenzyTherapieToFhirBundleMapper;
import io.github.bzkf.zenzytofhir.mappings.config.ZenzyToFhirConfig;
import io.github.dizuker.tofhir.config.ToFhirAutoConfiguration;
import java.io.IOException;
import java.util.List;
import org.approvaltests.Approvals;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
    })
@ComponentScan(basePackages = "io.github.bzkf.zenzytofhir.mappings")
@EnableConfigurationProperties(ZenzyToFhirConfig.class)
class ZenzyXlsxToFhirBundleMapperTest {
  private static final FhirContext fhirContext = FhirContext.forR4();
  private static List<ZenzyXlsxRow> rows;

  private final ZenzyXlsxRowConverter converter = new ZenzyXlsxRowConverter();

  @Autowired private ZenzyTherapieToFhirBundleMapper sut;

  @BeforeAll
  static void readFixture() throws IOException {
    try (var stream = new ZenzyXlsxReader().readRows(ZenzyXlsxReaderTest.FIXTURE)) {
      rows = stream.toList();
    }
  }

  private static ZenzyXlsxRow row(int rowNumber) {
    return rows.stream().filter(r -> r.rowNumber() == rowNumber).findFirst().orElseThrow();
  }

  /**
   * Rows of fixtures/zenzy-export-synthetic.xlsx: 2 a mapped infusion, 6 undiluted, 13 a Retoure
   * without Trägerlösung, 29 an unmapped Wirkstoff spelling, 57 two ingredients in one bag.
   */
  @ParameterizedTest
  @ValueSource(ints = {2, 6, 13, 29, 57})
  void map_withExportRow_shouldCreateExpectedFhirBundle(int rowNumber) {
    var mapped = sut.map(converter.convert(row(rowNumber)));

    var fhirJson =
        fhirContext.newJsonParser().setPrettyPrint(true).encodeResourceToString(mapped.get());
    Approvals.verify(
        fhirJson,
        Approvals.NAMES
            .withParameters("row-" + rowNumber)
            .withScrubber(FhirScrubbers.PROFILE_VERSION)
            .forFile()
            .withExtension(".fhir.json"));
  }

  @Test
  void map_withEveryExportRow_shouldCreateABundle() {
    for (var row : rows) {
      assertThat(sut.map(converter.convert(row))).as("row %d", row.rowNumber()).isPresent();
    }
  }
}
