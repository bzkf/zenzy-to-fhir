package io.github.bzkf.zenzytofhir.mappings;

import de.medizininformatikinitiative.kerndatensatz.medikation.Medikation;
import io.github.bzkf.zenzytofhir.models.ZenzyTherapie;
import io.github.dizuker.tofhir.IdUtils;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TimeZone;
import org.hl7.fhir.r4.model.BooleanType;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.DateTimeType;
import org.hl7.fhir.r4.model.Dosage;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.MedicationRequest;
import org.hl7.fhir.r4.model.MedicationRequest.MedicationRequestIntent;
import org.hl7.fhir.r4.model.MedicationRequest.MedicationRequestStatus;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.Timing;
import org.hl7.fhir.r4.model.Timing.TimingRepeatComponent;
import org.hl7.fhir.r4.model.Timing.UnitsOfTime;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class MedicationRequestMapper {
  private static final Logger LOG = LoggerFactory.getLogger(MedicationRequestMapper.class);
  private static final String MULTI_ELEMENT_DELIMITER = "\\\\n";
  private static final ZoneId DEFAULT_ZONE_ID = ZoneId.of("Europe/Berlin");

  private final FhirProperties fhirProps;
  private final ToCodingMapper applikationsartMapper;

  public MedicationRequestMapper(
      FhirProperties fhirProperties, ToCodingMapper applikationsartMapper) {
    this.fhirProps = fhirProperties;
    this.applikationsartMapper = applikationsartMapper;
  }

  public MedicationRequest map(
      @NonNull ZenzyTherapie therapie,
      @NonNull Reference medicationReference,
      @NonNull Reference patient) {
    // Mapping logic to convert ZenzyTherapieRecord to FHIR Bundle goes here
    var medicationRequest = new MedicationRequest();
    medicationRequest.getMeta().addProfile(Medikation.Profiles.miiPrMedikationMedicationRequest());

    var identifier =
        new Identifier()
            .setSystem(fhirProps.getSystems().identifiers().therapieMedicationRequestId())
            .setValue(therapie.herstellungsId());
    medicationRequest.addIdentifier(identifier);
    medicationRequest.setId(IdUtils.fromIdentifier(identifier));

    if (!StringUtils.hasText(therapie.status())) {
      LOG.warn("Status is unset. Defaulting to 'active'");
      medicationRequest.setStatus(MedicationRequestStatus.ACTIVE);
    } else {
      // Retoure/Cancelled if the third status flag is '1'
      if (therapie.status().charAt(2) == '1') {
        medicationRequest.setStatus(MedicationRequestStatus.CANCELLED);
      } else if (therapie.status().charAt(10) == '1') {
        medicationRequest.setStatus(MedicationRequestStatus.COMPLETED);
      } else {
        // set it to active by default, only cancelled or completed
        // are possible alternatives. In zenzy multiple
        // status can be set at the same time
        medicationRequest.setStatus(MedicationRequestStatus.ACTIVE);
      }
    }

    medicationRequest.setIntent(MedicationRequestIntent.ORDER);

    medicationRequest.setReported(new BooleanType(false));

    medicationRequest.setSubject(patient);

    var localDate = therapie.applikationsDatum().atZone(DEFAULT_ZONE_ID).toLocalDate();
    var zdt = ZonedDateTime.of(localDate, therapie.applikationsZeit(), DEFAULT_ZONE_ID);

    var fhirDateTime = new DateTimeType();
    fhirDateTime.setValue(Date.from(zdt.toInstant()));
    fhirDateTime.setTimeZone(TimeZone.getTimeZone(zdt.getZone()));

    var timing = new Timing();
    timing.setEvent(List.of(fhirDateTime));

    var dosage = new Dosage();
    dosage.setTiming(timing);
    // DosageDE expects either free text or structured dosage, so the texts go into notes instead
    if (StringUtils.hasText(therapie.applikationsart())) {
      medicationRequest.addNote().setText("Applikationsart: " + therapie.applikationsart().trim());
    }
    dosierungNote(therapie).ifPresent(text -> medicationRequest.addNote().setText(text));

    if (StringUtils.hasText(therapie.applikationsart())) {
      var mappedApplikationsart =
          applikationsartMapper.mapApplikationsart(therapie.applikationsart());
      if (mappedApplikationsart.isPresent()) {
        var applikationsart = mappedApplikationsart.get();

        if (applikationsart.routeSnomedCode() != null) {
          var route =
              new CodeableConcept()
                  .addCoding(
                      fhirProps
                          .fhir()
                          .codings()
                          .snomed()
                          .setCode(applikationsart.routeSnomedCode())
                          .setDisplay(applikationsart.routeSnomedDisplay()));
          dosage.setRoute(route);
        }

        if (applikationsart.methodSnomedCode() != null) {
          var method =
              new CodeableConcept()
                  .addCoding(
                      fhirProps
                          .fhir()
                          .codings()
                          .snomed()
                          .setCode(applikationsart.methodSnomedCode())
                          .setDisplay(applikationsart.methodSnomedDisplay()));
          dosage.setMethod(method);
        }

        if (applikationsart.duration() != null || applikationsart.durationMax() != null) {
          var repeat = new TimingRepeatComponent();
          timing.setRepeat(repeat);

          if (applikationsart.duration() != null) {
            repeat.setDuration(applikationsart.duration());
          }

          if (applikationsart.durationMax() != null) {
            repeat.setDurationMax(applikationsart.durationMax());
          }

          if (applikationsart.durationUcumUnit() != null) {
            repeat.setDurationUnit(UnitsOfTime.fromCode(applikationsart.durationUcumUnit()));
          }
        }
      } else {
        LOG.warn("Applikationsart '{}' could not be mapped", therapie.applikationsart());
      }
    } else {
      LOG.warn("Applikationsart is unset");
    }

    var quantity =
        new Quantity()
            .setCode("{Stueck}")
            .setUnit("1")
            .setSystem(fhirProps.fhir().systems().ucum())
            .setValue(1);
    dosage.addDoseAndRate().setDose(quantity);

    medicationRequest.addDosageInstruction(dosage);

    medicationRequest.setMedication(medicationReference);

    return medicationRequest;
  }

  /**
   * The prescribed dosage of each Wirkstoff, e.g. "Dosierung: Fluorouracil 2000 mg/m² (KOF);
   * Natriumfolinat 500 mg/m² (KOF)". Only a note: the Dosage's dose is the administered bag, and
   * DosageDE requires one dose unit per resource, so a per-m² or per-kg dose does not fit there.
   */
  static Optional<String> dosierungNote(ZenzyTherapie therapie) {
    if (!StringUtils.hasText(therapie.dosierung())) {
      return Optional.empty();
    }
    var dosierungen = split(therapie.dosierung());
    var wirkstoffe = split(therapie.wirkstoff());
    var einheiten = split(therapie.dosierungEinheit());
    var arten = split(therapie.dosierungsart());

    var parts = new ArrayList<String>();
    for (var i = 0; i < dosierungen.size(); i++) {
      var dosierung = formatDosierung(dosierungen.get(i), part(einheiten, i), part(arten, i));
      // name each part only if the parts and the Wirkstoffe line up
      var wirkstoff = wirkstoffe.size() == dosierungen.size() ? wirkstoffe.get(i) : null;
      parts.add(wirkstoff != null ? wirkstoff + " " + dosierung : dosierung);
    }
    return Optional.of("Dosierung: " + String.join("; ", parts));
  }

  /**
   * "500" with unit "mg" and Dosierungsart "KOF" becomes "500 mg/m² (KOF)". Without a unit, as in
   * most Kafka records, the amount stays unitless: "500 pro m² (KOF)". The export gives the whole
   * Dosierung, e.g. "500 mg/m²", without a Dosierungsart, so it is kept as it is.
   */
  private static String formatDosierung(String value, String einheit, String art) {
    if (art == null) {
      return einheit != null ? value + " " + einheit : value;
    }
    return switch (art.toUpperCase(Locale.ROOT)) {
      case "KOF" -> perBasis(value, einheit, "m²") + " (KOF)";
      case "GEW" -> perBasis(value, einheit, "kg") + " (GEW)";
      case "ABS" -> (einheit != null ? value + " " + einheit : value) + " (absolut)";
      case "AUC" -> "AUC " + value;
      default -> (einheit != null ? value + " " + einheit : value) + " (" + art + ")";
    };
  }

  private static String perBasis(String value, String einheit, String basis) {
    return einheit != null ? value + " " + einheit + "/" + basis : value + " pro " + basis;
  }

  private static List<String> split(String value) {
    if (!StringUtils.hasText(value)) {
      return List.of();
    }
    return Arrays.stream(value.split(MULTI_ELEMENT_DELIMITER)).map(String::trim).toList();
  }

  private static String part(List<String> parts, int index) {
    return index < parts.size() && StringUtils.hasText(parts.get(index)) ? parts.get(index) : null;
  }
}
