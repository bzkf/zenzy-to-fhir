package io.github.bzkf.zenzytofhir.xlsx;

/**
 * One data row of a Zenzy .xlsx export: the text of each cell as read, {@code null} where the cell
 * is blank or the column is missing. {@link ZenzyXlsxRowConverter} parses the values.
 *
 * @param rowNumber the row number as shown in Excel (the header is row 1)
 */
public record ZenzyXlsxRow(
    int rowNumber,
    String datum,
    String zeit,
    String herstellungsId,
    String herstellungsdatum,
    String herstellungszeit,
    String kisPatientenId,
    String wirkstoff,
    String dosierung,
    String dosis,
    String traegerloesung,
    String adVolumen,
    String volumenMl,
    String applikationsart,
    String apotheke,
    String retoure) {}
