package io.github.bzkf.zenzytofhir;

import org.approvaltests.core.Scrubber;
import org.approvaltests.scrubbers.RegExScrubber;

public final class FhirScrubbers {
  /**
   * Removes the version from canonical profile URLs, e.g. "|2027.0.0", so the snapshots don't
   * change with every update of the MII packages.
   */
  public static final Scrubber PROFILE_VERSION =
      new RegExScrubber("(?<=/StructureDefinition/[^\"|]{1,200})\\|[^\"]+", "");

  private FhirScrubbers() {}
}
