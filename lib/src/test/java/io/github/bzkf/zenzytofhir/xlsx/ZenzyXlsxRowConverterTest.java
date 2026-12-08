package io.github.bzkf.zenzytofhir.xlsx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class ZenzyXlsxRowConverterTest {
  private final ZenzyXlsxRowConverter sut = new ZenzyXlsxRowConverter();

  /** A row with only the required columns set; each test changes what it is about. */
  private static final class RowBuilder {
    private String datum = "26.10.1999";
    private String zeit = "09:30";
    private String wirkstoff = "Fluorouracil";
    private String dosierung;
    private String dosis = "900,00 mg";
    private String volumenMl;
    private String retoure;

    RowBuilder datum(String value) {
      datum = value;
      return this;
    }

    RowBuilder zeit(String value) {
      zeit = value;
      return this;
    }

    RowBuilder wirkstoff(String value) {
      wirkstoff = value;
      return this;
    }

    RowBuilder dosierung(String value) {
      dosierung = value;
      return this;
    }

    RowBuilder dosis(String value) {
      dosis = value;
      return this;
    }

    RowBuilder volumenMl(String value) {
      volumenMl = value;
      return this;
    }

    RowBuilder retoure(String value) {
      retoure = value;
      return this;
    }

    ZenzyXlsxRow build() {
      return new ZenzyXlsxRow(
          2,
          datum,
          zeit,
          "123456789",
          null,
          null,
          "1",
          wirkstoff,
          dosierung,
          dosis,
          null,
          null,
          volumenMl,
          null,
          null,
          retoure);
    }
  }

  private static RowBuilder row() {
    return new RowBuilder();
  }

  @Test
  void convert_withFullRow_shouldMatchTheKafkaConnectRecord() {
    var row =
        new ZenzyXlsxRow(
            2,
            "26.10.1999",
            "09:30",
            "123456789",
            "25.10.1999",
            "16:40",
            "1",
            "Fluorouracil",
            "500 mg/m²",
            "900,00 mg",
            "Glucose 5%",
            "Falsch",
            "500",
            "Kurzinfusion über 30 min",
            "Wahr",
            "Falsch");

    var therapie = sut.convert(row);

    // the same instant as APPLIKATIONSDATUM 940896000000 in fixtures/therapie-1.json
    assertThat(therapie.applikationsDatum()).isEqualTo(Instant.ofEpochMilli(940896000000L));
    assertThat(therapie.applikationsZeit()).isEqualTo(LocalTime.of(9, 30));
    assertThat(therapie.herstellungsId()).isEqualTo("123456789");
    assertThat(therapie.herstellungsZeitpunkt()).isEqualTo(LocalDateTime.of(1999, 10, 25, 16, 40));
    assertThat(therapie.kisPatientenId()).isEqualTo("1");
    assertThat(therapie.applikationsart()).isEqualTo("Kurzinfusion über 30 min");
    assertThat(therapie.traegerloesung()).isEqualTo("Glucose 5%");
    assertThat(therapie.gesamtvolumenNumeric()).isEqualTo(500.0);
    assertThat(therapie.wirkstoff()).isEqualTo("Fluorouracil");
    assertThat(therapie.dosierung()).isEqualTo("500 mg/m²");
    assertThat(therapie.dosis()).isEqualTo("900,00");
    assertThat(therapie.dosisEinheit()).isEqualTo("mg");
    assertThat(therapie.adVolumen()).isZero();
    assertThat(therapie.inApothekezubereiten()).isEqualTo(1);
    assertThat(therapie.status()).isEqualTo("00000000000000000000");
    assertThat(therapie.nr()).isNull();
    assertThat(therapie.autoNr()).isNull();
    assertThat(therapie.therapieNummer()).isNull();
  }

  @Test
  void convert_withMultipleIngredients_shouldJoinThemLikeKafkaConnect() {
    var row =
        row()
            .wirkstoff("Fluorouracil\nNatriumfolinat")
            .dosierung("2000 mg/m²\n500 mg/m²")
            .dosis("3800,00 mg\r\n950,00 mg")
            .build();

    var therapie = sut.convert(row);

    assertThat(therapie.wirkstoff()).isEqualTo("Fluorouracil\\nNatriumfolinat");
    assertThat(therapie.dosierung()).isEqualTo("2000 mg/m²\\n500 mg/m²");
    assertThat(therapie.dosis()).isEqualTo("3800,00\\n950,00");
    assertThat(therapie.dosisEinheit()).isEqualTo("mg\\nmg");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "1950,00 IE  | 1950,00 | IE",
        "28,00 µg    | 28,00   | µg",
        "1.500,5 mg  | 1.500,5 | mg",
        "1,5 Mio IE  | 1,5     | Mio IE",
      })
  void convert_withDosisUnit_shouldSplitAmountAndUnit(
      String dosis, String expectedAmount, String expectedUnit) {
    var therapie = sut.convert(row().dosis(dosis).build());

    assertThat(therapie.dosis()).isEqualTo(expectedAmount);
    assertThat(therapie.dosisEinheit()).isEqualTo(expectedUnit);
  }

  @Test
  void convert_withDosisWithoutUnit_shouldLeaveTheUnitUnset() {
    var therapie = sut.convert(row().dosis("540,00").build());

    assertThat(therapie.dosis()).isEqualTo("540,00");
    assertThat(therapie.dosisEinheit()).isNull();
  }

  @Test
  void convert_withRetoure_shouldSetTheRetoureStatusFlag() {
    var therapie = sut.convert(row().retoure("Wahr").build());

    assertThat(therapie.status()).isEqualTo("00100000000000000000");
  }

  @ParameterizedTest
  @CsvSource({"1.6, 1.6", "'1,6', 1.6", "1000, 1000.0"})
  void convert_withVolumen_shouldParseNumberAndGermanText(String volumen, double expected) {
    var therapie = sut.convert(row().volumenMl(volumen).build());

    assertThat(therapie.gesamtvolumenNumeric()).isEqualTo(expected);
  }

  @Test
  void convert_withOnlyRequiredColumns_shouldLeaveTheRestUnset() {
    var therapie = sut.convert(row().build());

    assertThat(therapie.status()).isNull();
    assertThat(therapie.traegerloesung()).isNull();
    assertThat(therapie.gesamtvolumenNumeric()).isNull();
    assertThat(therapie.herstellungsZeitpunkt()).isNull();
    assertThat(therapie.adVolumen()).isNull();
  }

  static Stream<Arguments> invalidRows() {
    return Stream.of(
        Arguments.of(
            Named.of("Datum", row().datum("2019-01-01")), "Datum '2019-01-01' is not a date"),
        Arguments.of(Named.of("Zeit", row().zeit("8 Uhr")), "Zeit '8 Uhr' is not a time"),
        Arguments.of(Named.of("Dosis", row().dosis("viel")), "Dosis 'viel' is not an amount"),
        Arguments.of(
            Named.of("Retoure", row().retoure("Ja")), "Retoure 'Ja' is neither Wahr nor Falsch"),
        Arguments.of(
            Named.of("Dosis units", row().wirkstoff("A\nB").dosis("3800,00 mg\n950,00")),
            "has a unit for some parts but not all"),
        Arguments.of(Named.of("no Datum", row().datum(null)), "Datum is empty"));
  }

  @ParameterizedTest
  @MethodSource("invalidRows")
  void convert_withInvalidRow_shouldNameColumnAndValue(RowBuilder row, String expectedMessage) {
    assertThatThrownBy(() -> sut.convert(row.build()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(expectedMessage);
  }
}
