package io.github.bzkf.zenzytofhir.mappings;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bzkf.zenzytofhir.models.ZenzyTherapie;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MedicationRequestMapperTest {

  private static ZenzyTherapie therapie(
      String wirkstoff, String dosierung, String einheit, String art) {
    return new ZenzyTherapie(
        null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
        wirkstoff, dosierung, einheit, art, null, null, null);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      nullValues = "null",
      value = {
        "Fluorouracil|500|null|KOF|Dosierung: Fluorouracil 500 pro m² (KOF)",
        "Fluorouracil|500|mg|KOF|Dosierung: Fluorouracil 500 mg/m² (KOF)",
        "Amphotericin lipos.|1|mg|GEW|Dosierung: Amphotericin lipos. 1 mg/kg (GEW)",
        "Methotrexat|75|null|ABS|Dosierung: Methotrexat 75 (absolut)",
        "Carboplatin|5|null|AUC|Dosierung: Carboplatin AUC 5",
        "Carboplatin|5|null|XYZ|Dosierung: Carboplatin 5 (XYZ)",
        // as the .xlsx export gives it: the whole Dosierung, without a Dosierungsart
        "Paclitaxel|80 mg/m²|null|null|Dosierung: Paclitaxel 80 mg/m²",
        "Fluorouracil\\nNatriumfolinat|2000\\n500|null|KOF\\nKOF|"
            + "Dosierung: Fluorouracil 2000 pro m² (KOF); Natriumfolinat 500 pro m² (KOF)",
        // more Wirkstoffe than Dosierungen: the parts cannot be named
        "A\\nB|500|null|KOF|Dosierung: 500 pro m² (KOF)",
      })
  void dosierungNote_shouldDescribeEachDosierung(
      String wirkstoff, String dosierung, String einheit, String art, String expected) {
    assertThat(MedicationRequestMapper.dosierungNote(therapie(wirkstoff, dosierung, einheit, art)))
        .hasValue(expected);
  }

  @ParameterizedTest
  @CsvSource(
      nullValues = "null",
      value = {"null", "' '"})
  void dosierungNote_withoutDosierung_shouldBeEmpty(String dosierung) {
    assertThat(MedicationRequestMapper.dosierungNote(therapie("X", dosierung, null, "KOF")))
        .isEmpty();
  }
}
