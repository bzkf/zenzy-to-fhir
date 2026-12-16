package io.github.bzkf.zenzytofhir.mappings;

import de.medizininformatikinitiative.kerndatensatz.medikation.Medikation;
import io.github.bzkf.zenzytofhir.models.MedicationAndStrength;
import io.github.bzkf.zenzytofhir.models.ZenzyTherapie;
import io.github.dizuker.tofhir.IdUtils;
import io.github.dizuker.tofhir.ReferenceUtils;
import java.util.List;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Medication;
import org.hl7.fhir.r4.model.Medication.MedicationStatus;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Ratio;
import org.hl7.fhir.r4.model.Reference;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class HergestellteMedicationMapper {
  private static final Logger LOG = LoggerFactory.getLogger(HergestellteMedicationMapper.class);

  private final FhirProperties fhirProps;

  public HergestellteMedicationMapper(FhirProperties fhirProperties) {
    this.fhirProps = fhirProperties;
  }

  public Medication map(
      @NonNull ZenzyTherapie therapie,
      @NonNull List<MedicationAndStrength> wirkstoffe,
      @Nullable Reference traegerLoesung) {
    var medication = new Medication();
    medication.getMeta().addProfile(Medikation.Profiles.miiPrMedikationMedication());

    var identifier =
        new Identifier()
            .setSystem(fhirProps.getSystems().identifiers().therapieMedicationId())
            .setValue(therapie.herstellungsId());
    medication.addIdentifier(identifier);
    medication.setId(IdUtils.fromIdentifier(identifier));
    medication.setStatus(MedicationStatus.ACTIVE);

    if (therapie.gesamtvolumenNumeric() != null && therapie.gesamtvolumenNumeric() > 0) {
      var quantity =
          new Quantity()
              .setValue(therapie.gesamtvolumenNumeric())
              .setUnit("milliliter")
              .setCode("mL")
              .setSystem(fhirProps.fhir().systems().ucum());
      var denominator =
          new Quantity()
              .setValue(1)
              .setUnit("1")
              .setCode("{Stueck}")
              .setSystem(fhirProps.fhir().systems().ucum());

      var amount = new Ratio().setNumerator(quantity).setDenominator(denominator);
      medication.setAmount(amount);
    }

    if (traegerLoesung != null) {
      var ingredient = medication.addIngredient().setIsActive(false).setItem(traegerLoesung);
      if (therapie.gesamtvolumenNumeric() != null && therapie.gesamtvolumenNumeric() > 0) {
        // the volume of the Traegerloesung in the volume of the prepared medication
        var numerator =
            new Quantity()
                .setValue(therapie.gesamtvolumenNumeric())
                .setUnit("milliliter")
                .setCode("mL")
                .setSystem(fhirProps.fhir().systems().ucum());
        var denominator =
            new Quantity()
                .setValue(therapie.gesamtvolumenNumeric())
                .setUnit("milliliter")
                .setCode("mL")
                .setSystem(fhirProps.fhir().systems().ucum());
        ingredient.setStrength(new Ratio().setNumerator(numerator).setDenominator(denominator));
      } else {
        LOG.warn(
            "Traegerloesung '{}' is set but the gesamtvolumen isn't. Leaving its strength unset.",
            therapie.traegerloesung());
      }
    }

    for (var wirkstoff : wirkstoffe) {
      var reference = ReferenceUtils.createReferenceTo(wirkstoff.medication());
      reference.setDisplay(wirkstoff.medication().getCode().getText());
      medication
          .addIngredient()
          .setIsActive(true)
          .setItem(reference)
          .setStrength(wirkstoff.strength());
    }

    return medication;
  }
}
