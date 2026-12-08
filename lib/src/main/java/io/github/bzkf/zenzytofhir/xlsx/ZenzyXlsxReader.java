package io.github.bzkf.zenzytofhir.xlsx;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;

/**
 * Streams the rows of the first sheet of a Zenzy .xlsx export, finding the columns by the header
 * row. Reads the file without loading it into memory as a whole.
 */
public class ZenzyXlsxReader {

  /**
   * Opens the export and returns its data rows. The returned stream holds the file open: close it,
   * e.g. with try-with-resources.
   *
   * @throws IllegalArgumentException if the header row lacks one of {@link
   *     ZenzyXlsxColumns#REQUIRED}
   */
  public Stream<ZenzyXlsxRow> readRows(Path file) throws IOException {
    var workbook = new ReadableWorkbook(file.toFile());
    Stream<Row> rows = null;
    try {
      rows = workbook.getFirstSheet().openStream();
      var iterator = rows.iterator();
      if (!iterator.hasNext()) {
        throw new IllegalArgumentException("The first sheet of " + file + " is empty");
      }

      var columns = readColumnIndexes(iterator.next());
      var missing =
          ZenzyXlsxColumns.REQUIRED.stream().filter(c -> !columns.containsKey(c)).toList();
      if (!missing.isEmpty()) {
        throw new IllegalArgumentException(
            "The header row of " + file + " lacks the columns " + missing);
      }

      var openRows = rows;
      return StreamSupport.stream(
              Spliterators.spliteratorUnknownSize(iterator, Spliterator.ORDERED), false)
          .map(row -> toRow(columns, row))
          .filter(Objects::nonNull)
          .onClose(
              () -> {
                openRows.close();
                closeUnchecked(workbook);
              });
    } catch (IOException | RuntimeException e) {
      if (rows != null) {
        rows.close();
      }
      workbook.close();
      throw e;
    }
  }

  /** The index of each column by its header; the first wins if a header repeats. */
  private static Map<String, Integer> readColumnIndexes(Row headerRow) {
    var columns = new HashMap<String, Integer>();
    for (int i = 0; i < headerRow.getCellCount(); i++) {
      var text = cellText(headerRow, i);
      if (text != null) {
        columns.putIfAbsent(text, i);
      }
    }
    return columns;
  }

  /** The row, or {@code null} if all its cells are blank. */
  private static ZenzyXlsxRow toRow(Map<String, Integer> columns, Row row) {
    var blank = true;
    for (int i = 0; i < row.getCellCount() && blank; i++) {
      blank = cellText(row, i) == null;
    }
    if (blank) {
      return null;
    }

    return new ZenzyXlsxRow(
        row.getRowNum(),
        cellText(row, columns, ZenzyXlsxColumns.DATUM),
        cellText(row, columns, ZenzyXlsxColumns.ZEIT),
        cellText(row, columns, ZenzyXlsxColumns.HERSTELLUNGS_ID),
        cellText(row, columns, ZenzyXlsxColumns.HERSTELLUNGSDATUM),
        cellText(row, columns, ZenzyXlsxColumns.HERSTELLUNGSZEIT),
        cellText(row, columns, ZenzyXlsxColumns.KIS_PATIENTEN_ID),
        cellText(row, columns, ZenzyXlsxColumns.WIRKSTOFF),
        cellText(row, columns, ZenzyXlsxColumns.DOSIERUNG),
        cellText(row, columns, ZenzyXlsxColumns.DOSIS),
        cellText(row, columns, ZenzyXlsxColumns.TRAEGERLOESUNG),
        cellText(row, columns, ZenzyXlsxColumns.AD_VOLUMEN),
        cellText(row, columns, ZenzyXlsxColumns.VOLUMEN_ML),
        cellText(row, columns, ZenzyXlsxColumns.APPLIKATIONSART),
        cellText(row, columns, ZenzyXlsxColumns.APOTHEKE),
        cellText(row, columns, ZenzyXlsxColumns.RETOURE));
  }

  private static String cellText(Row row, Map<String, Integer> columns, String column) {
    var index = columns.get(column);
    return index == null ? null : cellText(row, index);
  }

  private static String cellText(Row row, int index) {
    if (index >= row.getCellCount()) {
      return null;
    }
    var cell = row.getCell(index);
    return cell == null ? null : cellText(cell);
  }

  /** The cell's text, or {@code null} if it is blank. Numbers come in plain notation. */
  private static String cellText(Cell cell) {
    var text =
        switch (cell.getType()) {
          case EMPTY -> null;
          // e.g. an ID stored as a number: "20090824095", never "2.0090824095E10"
          case NUMBER -> cell.asNumber().stripTrailingZeros().toPlainString();
          case BOOLEAN -> cell.asBoolean().toString();
          case STRING -> cell.asString();
          default -> cell.getText();
        };
    return text == null || text.isBlank() ? null : text.strip();
  }

  private static void closeUnchecked(ReadableWorkbook workbook) {
    try {
      workbook.close();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
