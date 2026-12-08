package io.github.bzkf.zenzytofhir.xlsx;

import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.AD_VOLUMEN;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.APOTHEKE;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.DATUM;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.DOSIS;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.HERSTELLUNGSDATUM;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.HERSTELLUNGSZEIT;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.RETOURE;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.VOLUMEN_ML;
import static io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxColumns.ZEIT;

import io.github.bzkf.zenzytofhir.models.ZenzyTherapie;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Converts a row of a Zenzy .xlsx export into the {@link ZenzyTherapie} record that Kafka Connect
 * produces from the Zenzy database, so both sources share one mapping.
 *
 * <p>The export has no NR, AUTONR or THERAPIENUMMER: those fields stay {@code null}. Rows are
 * identified by their Herstellungs-ID.
 */
public class ZenzyXlsxRowConverter {

  /**
   * How the Kafka Connect records separate the parts of a multi-ingredient preparation: a literal
   * backslash followed by "n". The export uses line breaks instead.
   */
  static final String MULTI_ELEMENT_SEPARATOR = "\\n";

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm[:ss]");

  /** An amount and its unit, e.g. "3800,00 mg" or "1,5 Mio IE". */
  private static final Pattern AMOUNT_WITH_UNIT =
      Pattern.compile("^([0-9][0-9.]*(?:,[0-9]+)?)\\s*(.*)$");

  /** Zenzy's 20 status flags, of which the third marks a Retoure. */
  private static final int STATUS_LENGTH = 20;

  private static final int STATUS_RETOURE_INDEX = 2;

  public ZenzyTherapie convert(ZenzyXlsxRow row) {
    var dosis = splitAmounts(row.dosis());

    return new ZenzyTherapie(
        null,
        null,
        parseDate(DATUM, require(DATUM, row.datum())).atStartOfDay(ZoneOffset.UTC).toInstant(),
        parseTime(ZEIT, require(ZEIT, row.zeit())),
        row.applikationsart(),
        status(parseBoolean(RETOURE, row.retoure())),
        null,
        row.herstellungsId(),
        herstellungsZeitpunkt(row),
        null,
        toFlag(parseBoolean(APOTHEKE, row.apotheke())),
        row.traegerloesung(),
        null,
        parseDecimal(VOLUMEN_ML, row.volumenMl()),
        toFlag(parseBoolean(AD_VOLUMEN, row.adVolumen())),
        joinLines(row.wirkstoff()),
        joinLines(row.dosierung()),
        null,
        null,
        dosis == null ? null : dosis.amounts(),
        dosis == null ? null : dosis.units(),
        row.kisPatientenId());
  }

  private record Amounts(String amounts, String units) {}

  /**
   * Splits "3800,00 mg\n950,00 mg" into "3800,00\n950,00" and "mg\nmg", each joined with {@link
   * #MULTI_ELEMENT_SEPARATOR}. The units are {@code null} if no part has one.
   */
  private static Amounts splitAmounts(String value) {
    if (value == null) {
      return null;
    }

    var amounts = new ArrayList<String>();
    var units = new ArrayList<String>();
    for (var part : value.split("\\R")) {
      var matcher = AMOUNT_WITH_UNIT.matcher(part.strip());
      if (!matcher.matches()) {
        throw new IllegalArgumentException(
            "%s '%s' is not an amount with a unit".formatted(DOSIS, value));
      }
      amounts.add(matcher.group(1));
      units.add(matcher.group(2).strip());
    }

    var unitsGiven = units.stream().filter(u -> !u.isEmpty()).count();
    if (unitsGiven == 0) {
      return new Amounts(String.join(MULTI_ELEMENT_SEPARATOR, amounts), null);
    }
    if (unitsGiven != units.size()) {
      throw new IllegalArgumentException(
          "%s '%s' has a unit for some parts but not all".formatted(DOSIS, value));
    }
    return new Amounts(
        String.join(MULTI_ELEMENT_SEPARATOR, amounts), String.join(MULTI_ELEMENT_SEPARATOR, units));
  }

  private static String joinLines(String value) {
    if (value == null) {
      return null;
    }
    return String.join(
        MULTI_ELEMENT_SEPARATOR, Arrays.stream(value.split("\\R")).map(String::strip).toList());
  }

  // the column names only serve the error messages

  private static LocalDate parseDate(String column, String value) {
    try {
      return LocalDate.parse(value, DATE);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException(
          "%s '%s' is not a date like 31.12.2024".formatted(column, value), e);
    }
  }

  private static LocalTime parseTime(String column, String value) {
    try {
      return LocalTime.parse(value, TIME);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException(
          "%s '%s' is not a time like 13:45".formatted(column, value), e);
    }
  }

  private static LocalDateTime herstellungsZeitpunkt(ZenzyXlsxRow row) {
    if (row.herstellungsdatum() == null || row.herstellungszeit() == null) {
      return null;
    }
    return LocalDateTime.of(
        parseDate(HERSTELLUNGSDATUM, row.herstellungsdatum()),
        parseTime(HERSTELLUNGSZEIT, row.herstellungszeit()));
  }

  private static Boolean parseBoolean(String column, String value) {
    if (value == null) {
      return null;
    }
    return switch (value.toLowerCase(Locale.ROOT)) {
      case "wahr", "true", "1" -> true;
      case "falsch", "false", "0" -> false;
      default ->
          throw new IllegalArgumentException(
              "%s '%s' is neither Wahr nor Falsch".formatted(column, value));
    };
  }

  /** Reads "500", "1.6" (a number cell) or "1,6" (German text). */
  private static Double parseDecimal(String column, String value) {
    if (value == null) {
      return null;
    }
    var normalized = value.contains(",") ? value.replace(".", "").replace(',', '.') : value;
    try {
      return Double.valueOf(normalized);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("%s '%s' is not a number".formatted(column, value), e);
    }
  }

  private static String require(String column, String value) {
    if (value == null) {
      throw new IllegalArgumentException(column + " is empty");
    }
    return value;
  }

  private static Integer toFlag(Boolean value) {
    if (value == null) {
      return null;
    }
    return value ? 1 : 0;
  }

  /** The status string the mapper reads; the export only tells whether a row is a Retoure. */
  private static String status(Boolean retoure) {
    if (retoure == null) {
      return null;
    }
    var flags = new char[STATUS_LENGTH];
    Arrays.fill(flags, '0');
    if (retoure) {
      flags[STATUS_RETOURE_INDEX] = '1';
    }
    return new String(flags);
  }
}
