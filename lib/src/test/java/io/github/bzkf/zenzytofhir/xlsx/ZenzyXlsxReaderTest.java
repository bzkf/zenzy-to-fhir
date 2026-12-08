package io.github.bzkf.zenzytofhir.xlsx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.dhatim.fastexcel.Workbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZenzyXlsxReaderTest {
  static final Path FIXTURE = Path.of("src/test/resources/fixtures/zenzy-export-synthetic.xlsx");

  private final ZenzyXlsxReader sut = new ZenzyXlsxReader();

  @TempDir Path tempDir;

  @Test
  void readRows_withExport_shouldReturnEveryDataRow() throws IOException {
    try (var rows = sut.readRows(FIXTURE)) {
      var list = rows.toList();

      assertThat(list).hasSize(58);
      assertThat(list.getFirst())
          .isEqualTo(
              new ZenzyXlsxRow(
                  2,
                  "19.03.2019",
                  "00:00",
                  "900000783",
                  "21.03.2019",
                  "11:14",
                  "9000008",
                  "Paclitaxel",
                  "80 mg/m²",
                  "147,20 mg",
                  "NaCl 0.9%",
                  "Falsch",
                  "250",
                  "Infusion über 1 Stunde",
                  "Wahr",
                  "Falsch"));
    }
  }

  @Test
  void readRows_withNumberCells_shouldReadThemInPlainNotation() throws IOException {
    var file =
        write(
            List.of(ZenzyXlsxColumns.REQUIRED, List.of(ZenzyXlsxColumns.VOLUMEN_ML)),
            List.of(
                "01.01.2019", "08:00", 20090824095L, 1234567, "Fluorouracil", "500,00 mg", 1.6));

    try (var rows = sut.readRows(file)) {
      var row = rows.toList().getFirst();

      assertThat(row.herstellungsId()).isEqualTo("20090824095");
      assertThat(row.kisPatientenId()).isEqualTo("1234567");
      assertThat(row.volumenMl()).isEqualTo("1.6");
    }
  }

  @Test
  void readRows_withMissingRequiredColumn_shouldThrow() throws IOException {
    var headers = ZenzyXlsxColumns.REQUIRED.subList(1, ZenzyXlsxColumns.REQUIRED.size());
    var file = write(List.of(headers), List.of());

    assertThatThrownBy(() -> sut.readRows(file))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("[" + ZenzyXlsxColumns.DATUM + "]");
  }

  @Test
  void readRows_withBlankRows_shouldSkipThem() throws IOException {
    var file =
        write(
            List.of(ZenzyXlsxColumns.REQUIRED),
            List.of("01.01.2019", "08:00", "1", "2", "Fluorouracil", "500,00 mg"),
            List.of("", "", "", "", "", ""),
            List.of("02.01.2019", "08:00", "3", "2", "Fluorouracil", "500,00 mg"));

    try (var rows = sut.readRows(file)) {
      assertThat(rows.map(ZenzyXlsxRow::rowNumber).toList()).containsExactly(2, 4);
    }
  }

  /** Writes a sheet whose header row is the concatenation of headerParts. */
  @SafeVarargs
  private Path write(List<List<String>> headerParts, List<?>... dataRows) throws IOException {
    var file = tempDir.resolve("export.xlsx");
    try (var out = Files.newOutputStream(file)) {
      var workbook = new Workbook(out, "test", "1.0");
      var sheet = workbook.newWorksheet("Tabelle1");
      var headers = headerParts.stream().flatMap(List::stream).toList();
      for (int c = 0; c < headers.size(); c++) {
        sheet.value(0, c, headers.get(c));
      }
      for (int r = 0; r < dataRows.length; r++) {
        var values = dataRows[r];
        for (int c = 0; c < values.size(); c++) {
          switch (values.get(c)) {
            case Number n -> sheet.value(r + 1, c, n);
            case Boolean b -> sheet.value(r + 1, c, b);
            case Object o -> sheet.value(r + 1, c, o.toString());
          }
        }
      }
      workbook.finish();
    }
    return file;
  }
}
