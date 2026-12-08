package io.github.bzkf.zenzytofhir.xlsximport;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * One-shot import of Zenzy .xlsx exports.
 *
 * @param enabled run the import at startup instead of consuming the Kafka input topic, then exit
 * @param inputDirectory the folder whose *.xlsx files are imported; subfolders are ignored
 */
@ConfigurationProperties(prefix = "zenzy-to-fhir.xlsx-import")
public record XlsxImportProperties(boolean enabled, Path inputDirectory) {}
