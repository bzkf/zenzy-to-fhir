package io.github.bzkf.zenzytofhir.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** A Zenzy dose unit, e.g. "Mio IE", and its UCUM code and display. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MappedUnit(String unit, String ucumCode, String ucumDisplay) {}
