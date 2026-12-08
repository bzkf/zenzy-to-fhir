package io.github.bzkf.zenzytofhir.xlsx;

import java.util.List;

/** Column headers of a Zenzy "Therapien" .xlsx export. */
public final class ZenzyXlsxColumns {
  public static final String DATUM = "Datum";
  public static final String ZEIT = "Zeit";
  public static final String HERSTELLUNGS_ID = "Herstellungs-ID";
  public static final String HERSTELLUNGSDATUM = "Herstellungsdatum";
  public static final String HERSTELLUNGSZEIT = "Herstellungszeit";
  public static final String KIS_PATIENTEN_ID = "KIS-Patienten-ID";
  public static final String WIRKSTOFF = "Wirkstoff";
  public static final String DOSIERUNG = "Dosierung";
  public static final String DOSIS = "Dosis";
  public static final String TRAEGERLOESUNG = "Trägerlösung";
  public static final String AD_VOLUMEN = "AdVolumen";
  public static final String VOLUMEN_ML = "Volumen (ml)";
  public static final String APPLIKATIONSART = "Applikationsart";
  public static final String APOTHEKE = "Apotheke";
  public static final String RETOURE = "Retoure";

  /** Columns without which no row of the export can be mapped. */
  public static final List<String> REQUIRED =
      List.of(DATUM, ZEIT, HERSTELLUNGS_ID, KIS_PATIENTEN_ID, WIRKSTOFF, DOSIS);

  private ZenzyXlsxColumns() {}
}
