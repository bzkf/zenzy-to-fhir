package io.github.bzkf.zenzytofhir.mappings;

import io.github.bzkf.zenzytofhir.models.MedicationAndStrength;
import io.github.bzkf.zenzytofhir.models.WirkstoffDosis;
import io.github.bzkf.zenzytofhir.models.ZenzyTherapie;
import io.github.dizuker.tofhir.FhirExtensions.DataAbsentReason;
import io.github.dizuker.tofhir.IdUtils;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Enumerations;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Medication;
import org.hl7.fhir.r4.model.Medication.MedicationStatus;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Ratio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class WirkstoffMedicationMapper {
  private static final Logger LOG = LoggerFactory.getLogger(WirkstoffMedicationMapper.class);

  private static final String MULTI_ELEMENT_DELIMITER = "\\\\n";

  /** A German decimal: "900", "15,00", or with correctly grouped thousands "1.500,00". */
  private static final Pattern GERMAN_DECIMAL =
      Pattern.compile("^(?:\\d{1,3}(?:\\.\\d{3})+|\\d+)(?:,\\d+)?$");

  private final FhirProperties fhirProps;
  private final ToCodingMapper toCodingMapper;

  public WirkstoffMedicationMapper(FhirProperties fhirProperties, ToCodingMapper toCodingMapper) {
    this.fhirProps = fhirProperties;
    this.toCodingMapper = toCodingMapper;
  }

  public List<MedicationAndStrength> map(ZenzyTherapie therapie) {
    var result = new ArrayList<MedicationAndStrength>();

    var wirkstoffe = therapie.wirkstoff().split(MULTI_ELEMENT_DELIMITER);
    var dosen = therapie.dosis().split(MULTI_ELEMENT_DELIMITER);

    // unset in most Kafka records: their doses are mapped without a unit rather than a guessed one
    final var dosisEinheit =
        StringUtils.hasText(therapie.dosisEinheit())
            ? therapie.dosisEinheit().split(MULTI_ELEMENT_DELIMITER)
            : new String[wirkstoffe.length];

    if (wirkstoffe.length != dosen.length) {
      throw new IllegalArgumentException("substance and dosis length mismatch");
    }

    if (wirkstoffe.length != dosisEinheit.length) {
      throw new IllegalArgumentException("substance and dosis unit length mismatch");
    }

    var zipped =
        IntStream.range(0, wirkstoffe.length)
            .mapToObj(
                i -> {
                  var einheit =
                      StringUtils.hasText(dosisEinheit[i]) ? dosisEinheit[i].trim() : null;
                  return new WirkstoffDosis(wirkstoffe[i], parseGermanDecimal(dosen[i]), einheit);
                })
            .toList();

    for (var wirkstoffDosis : zipped) {
      var medication = new Medication();
      medication.getMeta().addProfile(fhirProps.getProfiles().miiMedication());

      var identifier =
          new Identifier()
              .setSystem(fhirProps.getSystems().identifiers().therapieWirkstoffMedicationId())
              .setValue(MappingUtils.SLUGIFY.slugify(wirkstoffDosis.wirkstoff()));
      medication.addIdentifier(identifier);
      medication.setId(IdUtils.fromIdentifier(identifier));
      medication.setStatus(MedicationStatus.ACTIVE);

      var medicationCode = new CodeableConcept();
      medicationCode.setText(wirkstoffDosis.wirkstoff());

      var maybeMapped = toCodingMapper.mapWirkstoff(wirkstoffDosis.wirkstoff());
      if (maybeMapped.isPresent()) {
        var mapped = maybeMapped.get();
        var atc = fhirProps.fhir().codings().atc();
        if (StringUtils.hasText(mapped.atcCode())) {
          atc.setCode(mapped.atcCode()).setDisplay(mapped.atcDisplay());
          medicationCode.addCoding(atc);
        } else {
          // MII Medications require code to be set
          medicationCode.addCoding(
              DataAbsentReason.codeableConcept(Enumerations.DataAbsentReason.UNKNOWN)
                  .getCodingFirstRep());
        }

        if (StringUtils.hasText(mapped.snomedCode())) {
          var ingredient =
              fhirProps
                  .fhir()
                  .codings()
                  .snomed()
                  .setCode(mapped.snomedCode())
                  .setDisplay(mapped.snomedDisplay());
          medication.addIngredient().setItem(new CodeableConcept().addCoding(ingredient));
        } else {
          // MII Medications require ingredient to be set, including at least one coding
          medication
              .addIngredient()
              .setItem(
                  DataAbsentReason.codeableConcept(Enumerations.DataAbsentReason.NOTAPPLICABLE));
        }

      } else {
        LOG.warn("Couldn't map wirkstoff {}", wirkstoffDosis.wirkstoff());
        medicationCode.addCoding(
            DataAbsentReason.codeableConcept(Enumerations.DataAbsentReason.UNKNOWN)
                .getCodingFirstRep());
        // MII Medications require ingredient to be set, including at least one coding
        medication
            .addIngredient()
            .setItem(
                DataAbsentReason.codeableConcept(Enumerations.DataAbsentReason.UNKNOWN)
                    .setText(wirkstoffDosis.wirkstoff()));
      }

      medication.setCode(medicationCode);

      // the amount of the Wirkstoff in the prepared medication, e.g. 900 mg in 500 mL
      var numerator = new Quantity().setValue(wirkstoffDosis.dosis().doubleValue());
      if (wirkstoffDosis.dosisEinheit() != null) {
        var unit =
            toCodingMapper
                .mapUnit(wirkstoffDosis.dosisEinheit())
                .orElseThrow(
                    () ->
                        new IllegalArgumentException(
                            "Dosis unit '%s' of Wirkstoff '%s' has no UCUM mapping"
                                .formatted(
                                    wirkstoffDosis.dosisEinheit(), wirkstoffDosis.wirkstoff())));
        numerator
            .setUnit(unit.ucumDisplay())
            .setCode(unit.ucumCode())
            .setSystem(fhirProps.fhir().systems().ucum());
      } else {
        LOG.warn(
            "Dosis unit of Wirkstoff '{}' is unset. Mapping its dosis without a unit.",
            wirkstoffDosis.wirkstoff());
      }
      var strength = new Ratio();
      strength.setNumerator(numerator);

      var denominator = new Quantity();
      if (therapie.gesamtvolumenNumeric() != null && therapie.gesamtvolumenNumeric() > 0) {
        denominator
            .setValue(therapie.gesamtvolumenNumeric())
            .setUnit("milliliter")
            .setCode("mL")
            .setSystem(fhirProps.fhir().systems().ucum());
      } else {
        LOG.debug("gesamtvolumen is unset, assuming undiluted medication");
        denominator
            .setValue(1)
            .setUnit("1")
            .setCode("{Stueck}")
            .setSystem(fhirProps.fhir().systems().ucum());
      }

      strength.setDenominator(denominator);

      result.add(new MedicationAndStrength(medication, strength));
    }

    return result;
  }

  /**
   * Parses a German decimal such as "3300,00" or "1.500,00". Unlike {@link
   * java.text.NumberFormat#parse(String)}, it rejects trailing text ("12abc") and dots that are not
   * thousands separators ("1.5", which NumberFormat reads as 15).
   */
  static BigDecimal parseGermanDecimal(String value) {
    var trimmed = value.trim();
    if (!GERMAN_DECIMAL.matcher(trimmed).matches()) {
      throw new IllegalArgumentException(
          "Dosis '%s' is not a German decimal like 1.500,25".formatted(value));
    }
    return new BigDecimal(trimmed.replace(".", "").replace(',', '.'));
  }
}
