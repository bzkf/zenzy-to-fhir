package io.github.bzkf.zenzytofhir.mappings;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvParser;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import io.github.bzkf.zenzytofhir.mappings.config.ZenzyToFhirConfig;
import io.github.bzkf.zenzytofhir.models.MappedApplikationsart;
import io.github.bzkf.zenzytofhir.models.MappedTraegerloesung;
import io.github.bzkf.zenzytofhir.models.MappedUnit;
import io.github.bzkf.zenzytofhir.models.MappedWirkstoff;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ToCodingMapper {
  private final Map<String, MappedApplikationsart> applikationsartMapping = new HashMap<>();
  private final Map<String, MappedTraegerloesung> traegerloesungMapping = new HashMap<>();
  private final Map<String, MappedWirkstoff> wirkstoffMapping = new HashMap<>();
  private final Map<String, MappedUnit> unitMapping = new HashMap<>();
  private final List<Path> extraUnitPaths;

  @Value("${zenzy-to-fhir.mappings.wirkstoff.extra-path:}")
  private String extraWirkstoffPath;

  public ToCodingMapper(ZenzyToFhirConfig config) {
    var units = config.mappings() != null ? config.mappings().units() : null;
    this.extraUnitPaths =
        units != null && units.extraPaths() != null ? units.extraPaths() : List.of();
  }

  @PostConstruct
  public void init() throws IOException {
    var mapper =
        CsvMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            // empty cells must become null, not "", so unset codes are skipped by the mappers
            .enable(CsvParser.Feature.EMPTY_STRING_AS_NULL)
            .build();

    var schema = CsvSchema.emptySchema().withHeader().withColumnSeparator(';');

    var resource = new ClassPathResource("mappings/applikationsart.csv");
    var values =
        mapper
            .readerFor(MappedApplikationsart.class)
            .with(schema)
            .readValues(resource.getInputStream())
            .readAll();

    for (var value : values) {
      var row = (MappedApplikationsart) value;
      applikationsartMapping.put(row.applikationsart(), row);
    }

    resource = new ClassPathResource("mappings/traegerloesung.csv");
    values =
        mapper
            .readerFor(MappedTraegerloesung.class)
            .with(schema)
            .readValues(resource.getInputStream())
            .readAll();
    for (var value : values) {
      var row = (MappedTraegerloesung) value;
      traegerloesungMapping.put(row.traegerloesung(), row);
    }

    resource = new ClassPathResource("mappings/wirkstoffe.csv");
    values =
        mapper
            .readerFor(MappedWirkstoff.class)
            .with(schema)
            .readValues(resource.getInputStream())
            .readAll();
    for (var value : values) {
      var row = (MappedWirkstoff) value;
      wirkstoffMapping.put(row.wirkstoff(), row);
    }

    resource = new ClassPathResource("mappings/units.csv");
    values =
        mapper
            .readerFor(MappedUnit.class)
            .with(schema)
            .readValues(resource.getInputStream())
            .readAll();
    for (var value : values) {
      var row = (MappedUnit) value;
      unitMapping.put(row.unit(), row);
    }

    // unlike the Wirkstoff mappings, a missing file is an error, as unmapped units fail the mapping
    for (var extraPath : extraUnitPaths) {
      if (!Files.isRegularFile(extraPath)) {
        throw new IllegalStateException(
            "The extra unit mappings file " + extraPath + " does not exist");
      }
      try (var stream = Files.newInputStream(extraPath)) {
        values = mapper.readerFor(MappedUnit.class).with(schema).readValues(stream).readAll();
      }
      for (var value : values) {
        var row = (MappedUnit) value;
        unitMapping.put(row.unit(), row);
      }
    }

    // Load extra wirkstoff mappings if path is configured
    if (StringUtils.hasText(extraWirkstoffPath)) {
      var extraPath = Paths.get(extraWirkstoffPath);
      if (Files.exists(extraPath)) {
        values =
            mapper
                .readerFor(MappedWirkstoff.class)
                .with(schema)
                .readValues(Files.newInputStream(extraPath))
                .readAll();
        for (var value : values) {
          var row = (MappedWirkstoff) value;
          wirkstoffMapping.put(row.wirkstoff(), row);
        }
      }
    }
  }

  public Optional<MappedApplikationsart> mapApplikationsart(@NonNull String applikationsartText) {
    var applikationsart = applikationsartMapping.get(applikationsartText.trim());
    return Optional.ofNullable(applikationsart);
  }

  public Optional<MappedTraegerloesung> mapTraegerloesung(@NonNull String traegerloesungText) {
    var traegerloesung = traegerloesungMapping.get(traegerloesungText.trim());
    return Optional.ofNullable(traegerloesung);
  }

  /** The UCUM code and display of a Zenzy dose unit such as "mg" or "Mio IE". */
  public Optional<MappedUnit> mapUnit(@NonNull String unitText) {
    return Optional.ofNullable(unitMapping.get(unitText.trim()));
  }

  public Optional<MappedWirkstoff> mapWirkstoff(@NonNull String wirkstoffText) {
    var wirkstoff = wirkstoffMapping.get(wirkstoffText.trim());
    return Optional.ofNullable(wirkstoff);
  }
}
