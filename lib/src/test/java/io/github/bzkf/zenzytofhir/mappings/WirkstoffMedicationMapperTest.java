package io.github.bzkf.zenzytofhir.mappings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class WirkstoffMedicationMapperTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "900|900",
        "15,00|15.00",
        "3300,00|3300.00",
        "2,2|2.2",
        "1.500,00|1500.00",
        "12.345.678|12345678",
        " 65,00 |65.00",
      })
  void parseGermanDecimal_withGermanDecimal_shouldParseIt(String value, BigDecimal expected) {
    assertThat(WirkstoffMedicationMapper.parseGermanDecimal(value)).isEqualByComparingTo(expected);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"12abc", "1.5", "1.50", "1.5000", "1,2,3", ",5", "5,", "-5", "", " ", "1 000"})
  void parseGermanDecimal_withAnythingElse_shouldThrow(String value) {
    assertThatThrownBy(() -> WirkstoffMedicationMapper.parseGermanDecimal(value))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("'" + value + "'");
  }
}
