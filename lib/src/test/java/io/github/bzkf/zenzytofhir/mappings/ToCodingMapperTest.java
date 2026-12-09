package io.github.bzkf.zenzytofhir.mappings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bzkf.zenzytofhir.mappings.config.ZenzyToFhirConfig;
import io.github.bzkf.zenzytofhir.mappings.config.ZenzyToFhirConfig.Mappings;
import io.github.bzkf.zenzytofhir.mappings.config.ZenzyToFhirConfig.Units;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ToCodingMapperTest {

  private static ToCodingMapper withExtraUnitPaths(Path... paths) throws IOException {
    var sut =
        new ToCodingMapper(
            new ZenzyToFhirConfig(null, new Mappings(null, new Units(List.of(paths)))));
    sut.init();
    return sut;
  }

  @Test
  void mapUnit_withBundledUnits_shouldMapToUcum() throws IOException {
    var sut = withExtraUnitPaths();

    assertThat(sut.mapUnit("µg")).hasValueSatisfying(e -> assertThat(e.ucumCode()).isEqualTo("ug"));
    assertThat(sut.mapUnit("Mio IE"))
        .hasValueSatisfying(e -> assertThat(e.ucumCode()).isEqualTo("10*6.[iU]"));
    assertThat(sut.mapUnit("mmol")).isEmpty();
  }

  @Test
  void mapUnit_withExtraFile_shouldAddItsUnits() throws IOException {
    var sut = withExtraUnitPaths(Path.of("src/test/resources/fixtures/units-extra.csv"));

    assertThat(sut.mapUnit("mmol"))
        .hasValueSatisfying(e -> assertThat(e.ucumCode()).isEqualTo("mmol"));
    assertThat(sut.mapUnit("mg")).isPresent();
  }

  @Test
  void mapApplikationsart_withEmptyCells_shouldReturnNullNotEmptyString() throws IOException {
    var sut = withExtraUnitPaths();

    assertThat(sut.mapApplikationsart("benzylalkoholfrei"))
        .hasValueSatisfying(
            e -> {
              assertThat(e.routeSnomedCode()).isNull();
              assertThat(e.methodSnomedCode()).isNull();
              assertThat(e.durationUcumUnit()).isNull();
            });
    assertThat(sut.mapApplikationsart("intraventrikulär"))
        .hasValueSatisfying(
            e -> {
              assertThat(e.routeSnomedCode()).isEqualTo("420287000");
              assertThat(e.methodSnomedCode()).isNull();
            });
  }

  @Test
  void init_withMissingExtraFile_shouldThrow() {
    assertThatThrownBy(() -> withExtraUnitPaths(Path.of("does-not-exist.csv")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("does-not-exist.csv");
  }
}
