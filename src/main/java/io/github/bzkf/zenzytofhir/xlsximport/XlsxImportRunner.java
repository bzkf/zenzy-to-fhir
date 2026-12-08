package io.github.bzkf.zenzytofhir.xlsximport;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.bzkf.zenzytofhir.ZenzyToFhirProcessor;
import io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxReader;
import io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxRow;
import io.github.bzkf.zenzytofhir.xlsx.ZenzyXlsxRowConverter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Maps every row of the Zenzy .xlsx exports in a folder to FHIR and sends the bundles to the output
 * topic, then exits: with 0 if every file and row was imported or deliberately skipped, 1
 * otherwise.
 */
@Component
@ConditionalOnBooleanProperty("zenzy-to-fhir.xlsx-import.enabled")
@EnableConfigurationProperties(XlsxImportProperties.class)
public class XlsxImportRunner implements ApplicationRunner {
  private static final Logger LOG = LoggerFactory.getLogger(XlsxImportRunner.class);

  static final String OUTPUT_BINDING = "xlsx-out";
  private static final int PROGRESS_INTERVAL = 10_000;

  private final XlsxImportProperties properties;
  private final ZenzyToFhirProcessor processor;
  private final StreamBridge streamBridge;
  private final ConfigurableApplicationContext context;
  private final boolean kafkaInputEnabled;
  private final ZenzyXlsxReader reader = new ZenzyXlsxReader();
  private final ZenzyXlsxRowConverter converter = new ZenzyXlsxRowConverter();

  public XlsxImportRunner(
      XlsxImportProperties properties,
      ZenzyToFhirProcessor processor,
      StreamBridge streamBridge,
      ConfigurableApplicationContext context,
      @Value("${spring.cloud.stream.bindings.sink-in-0.consumer.auto-startup:true}")
          boolean kafkaInputEnabled) {
    this.properties = properties;
    this.processor = processor;
    this.streamBridge = streamBridge;
    this.context = context;
    this.kafkaInputEnabled = kafkaInputEnabled;
  }

  /** What an import did. */
  public record Result(
      int files, int failedFiles, long rows, long sent, long skipped, long failedRows) {
    public int exitCode() {
      return files == 0 || failedFiles > 0 || failedRows > 0 ? 1 : 0;
    }
  }

  @Override
  public void run(ApplicationArguments args) throws IOException {
    if (kafkaInputEnabled) {
      throw new IllegalStateException(
          "The xlsx import exits when done, which would stop the Kafka consumer too:"
              + " set KAFKA_INPUT_ENABLED=false when XLSX_IMPORT_ENABLED=true");
    }

    var result = importAll();

    System.exit(SpringApplication.exit(context, result::exitCode));
  }

  Result importAll() throws IOException {
    var directory = properties.inputDirectory();
    if (directory == null || !Files.isDirectory(directory)) {
      throw new IllegalStateException("The xlsx import directory " + directory + " is no folder");
    }

    var files = listExports(directory);
    if (files.isEmpty()) {
      LOG.error("Found no .xlsx files in {}", directory);
      return new Result(0, 0, 0, 0, 0, 0);
    }
    LOG.info("Importing {} .xlsx files from {}", files.size(), directory);

    var counts = new Counts();
    for (var file : files) {
      importFile(file, counts);
    }

    var result =
        new Result(
            files.size(),
            counts.failedFiles,
            counts.rows,
            counts.sent,
            counts.skipped,
            counts.failedRows);
    LOG.info(
        "Finished the xlsx import {} {} {} {} {} {}",
        kv("files", result.files()),
        kv("failedFiles", result.failedFiles()),
        kv("rows", result.rows()),
        kv("sent", result.sent()),
        kv("skipped", result.skipped()),
        kv("failedRows", result.failedRows()));
    return result;
  }

  private static List<Path> listExports(Path directory) throws IOException {
    try (var paths = Files.list(directory)) {
      return paths
          .filter(Files::isRegularFile)
          .filter(
              p -> {
                var name = p.getFileName().toString();
                // "~$name.xlsx" is the lock file Excel keeps next to an open workbook
                return name.toLowerCase(Locale.ROOT).endsWith(".xlsx") && !name.startsWith("~$");
              })
          .sorted()
          .toList();
    }
  }

  private void importFile(Path file, Counts counts) {
    try (var _ = MDC.putCloseable("xlsxFile", file.getFileName().toString())) {
      LOG.info("Importing {}", file);
      var rowsBefore = counts.rows;
      try (var rows = reader.readRows(file)) {
        rows.forEach(row -> importRow(row, counts));
      } catch (IOException | RuntimeException e) {
        counts.failedFiles++;
        LOG.error("Failed to read {} after {} rows", file, counts.rows - rowsBefore, e);
      }
    }
  }

  private void importRow(ZenzyXlsxRow row, Counts counts) {
    counts.rows++;
    try (var _ = MDC.putCloseable("xlsxRow", String.valueOf(row.rowNumber()))) {
      var message = processor.process(converter.convert(row));
      if (message.isEmpty()) {
        counts.skipped++;
      } else if (streamBridge.send(OUTPUT_BINDING, message.get())) {
        counts.sent++;
      } else {
        counts.failedRows++;
        LOG.error("Failed to send the bundle of row {}", row.rowNumber());
      }
    } catch (RuntimeException e) {
      counts.failedRows++;
      LOG.error("Failed to import row {}: {}", row.rowNumber(), e.getMessage());
      LOG.debug("Failure details", e);
    }

    if (counts.rows % PROGRESS_INTERVAL == 0) {
      LOG.info("Imported {} rows so far", counts.rows);
    }
  }

  private static final class Counts {
    private int failedFiles;
    private long rows;
    private long sent;
    private long skipped;
    private long failedRows;
  }
}
