package io.github.bzkf.zenzytofhir.mappings;

import io.github.bzkf.zenzytofhir.mappings.config.ZenzyToFhirConfig;
import io.github.dizuker.tofhir.IdUtils;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.ContactPoint.ContactPointSystem;
import org.hl7.fhir.r4.model.Device;
import org.hl7.fhir.r4.model.Device.DeviceNameType;
import org.hl7.fhir.r4.model.Device.FHIRDeviceStatus;
import org.hl7.fhir.r4.model.Identifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DeviceMapper {
  private final FhirProperties fhirProps;
  private final String version;

  public DeviceMapper(FhirProperties fhirProperties, ZenzyToFhirConfig config) {
    this.fhirProps = fhirProperties;
    this.version = resolveVersion(config.version());
  }

  /**
   * The configured version if set, e.g. to keep test snapshots stable; otherwise the
   * Implementation-Version of the library jar's manifest, which is missing when the classes are not
   * loaded from the jar, e.g. in the IDE.
   */
  static String resolveVersion(String configuredVersion) {
    if (StringUtils.hasText(configuredVersion)) {
      return configuredVersion;
    }
    var manifestVersion = DeviceMapper.class.getPackage().getImplementationVersion();
    return StringUtils.hasText(manifestVersion) ? manifestVersion : "unknown";
  }

  public Device map() {
    var device = new Device();
    var identifier =
        new Identifier()
            .setSystem(fhirProps.getSystems().identifiers().deviceId())
            .setValue("zenzy-to-fhir-v" + version);
    device.addIdentifier(identifier);
    device.setId(IdUtils.fromIdentifier(identifier));
    device.setStatus(FHIRDeviceStatus.ACTIVE);
    device.setManufacturer("https://github.com/bzkf/");
    device.addDeviceName().setName("Zenzy-to-FHIR").setType(DeviceNameType.USERFRIENDLYNAME);
    device.setType(
        new CodeableConcept(
            fhirProps
                .fhir()
                .codings()
                .snomed()
                .setCode("706689003")
                .setDisplay("Application program software (physical object)")));

    device.addVersion().setValue(version);
    device
        .addContact()
        .setSystem(ContactPointSystem.URL)
        .setValue("https://github.com/bzkf/zenzy-to-fhir/issues");

    return device;
  }
}
