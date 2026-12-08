package io.github.bzkf.zenzytofhir.xlsximport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.bzkf.zenzytofhir.ZenzyToFhirProcessor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.hl7.fhir.r4.model.Bundle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

class XlsxImportRunnerTest {
  private static final Path FIXTURE =
      Path.of("lib/src/test/resources/fixtures/zenzy-export-synthetic.xlsx");
  private static final int FIXTURE_ROWS = 58;

  @TempDir Path inputDirectory;

  private ZenzyToFhirProcessor processor;
  private StreamBridge streamBridge;
  private final Message<Bundle> message = MessageBuilder.withPayload(new Bundle()).build();

  @BeforeEach
  void setUp() {
    processor = mock(ZenzyToFhirProcessor.class);
    streamBridge = mock(StreamBridge.class);
    when(processor.process(any())).thenReturn(Optional.of(message));
    when(streamBridge.send(any(), any())).thenReturn(true);
  }

  private XlsxImportRunner runner(boolean kafkaInputEnabled) {
    return new XlsxImportRunner(
        new XlsxImportProperties(true, inputDirectory),
        processor,
        streamBridge,
        mock(ConfigurableApplicationContext.class),
        kafkaInputEnabled);
  }

  private void copyFixture(String name) throws IOException {
    Files.copy(FIXTURE, inputDirectory.resolve(name));
  }

  @Test
  void importAll_withExports_shouldSendEveryRow() throws IOException {
    copyFixture("a.xlsx");
    copyFixture("b.XLSX");

    var result = runner(false).importAll();

    assertThat(result)
        .isEqualTo(new XlsxImportRunner.Result(2, 0, 2L * FIXTURE_ROWS, 2L * FIXTURE_ROWS, 0, 0));
    assertThat(result.exitCode()).isZero();
    verify(streamBridge, times(2 * FIXTURE_ROWS))
        .send(eq(XlsxImportRunner.OUTPUT_BINDING), eq(message));
  }

  @Test
  void importAll_withUnmappableRow_shouldSkipIt() throws IOException {
    copyFixture("export.xlsx");
    when(processor.process(argThat(t -> "900000783".equals(t.herstellungsId()))))
        .thenReturn(Optional.empty());

    var result = runner(false).importAll();

    assertThat(result.skipped()).isEqualTo(1);
    assertThat(result.sent()).isEqualTo(FIXTURE_ROWS - 1);
    assertThat(result.exitCode()).isZero();
  }

  @Test
  void importAll_withFailingRow_shouldImportTheRestAndFail() throws IOException {
    copyFixture("export.xlsx");
    when(processor.process(argThat(t -> "900000783".equals(t.herstellungsId()))))
        .thenThrow(new IllegalArgumentException("substance and dosis length mismatch"));

    var result = runner(false).importAll();

    assertThat(result.failedRows()).isEqualTo(1);
    assertThat(result.sent()).isEqualTo(FIXTURE_ROWS - 1);
    assertThat(result.exitCode()).isEqualTo(1);
  }

  @Test
  void importAll_withRefusedSend_shouldFail() throws IOException {
    copyFixture("export.xlsx");
    when(streamBridge.send(any(), any())).thenReturn(false);

    var result = runner(false).importAll();

    assertThat(result.failedRows()).isEqualTo(FIXTURE_ROWS);
    assertThat(result.exitCode()).isEqualTo(1);
  }

  @Test
  void importAll_withUnreadableFile_shouldImportTheOthersAndFail() throws IOException {
    copyFixture("a.xlsx");
    Files.writeString(inputDirectory.resolve("b.xlsx"), "not a workbook");

    var result = runner(false).importAll();

    assertThat(result.failedFiles()).isEqualTo(1);
    assertThat(result.sent()).isEqualTo(FIXTURE_ROWS);
    assertThat(result.exitCode()).isEqualTo(1);
  }

  @Test
  void importAll_shouldIgnoreLockFilesOtherFilesAndSubfolders() throws IOException {
    Files.writeString(inputDirectory.resolve("~$export.xlsx"), "lock");
    Files.writeString(inputDirectory.resolve("notes.txt"), "notes");
    Files.createDirectory(inputDirectory.resolve("old.xlsx"));
    copyFixture("export.xlsx");

    var result = runner(false).importAll();

    assertThat(result.files()).isEqualTo(1);
    assertThat(result.exitCode()).isZero();
  }

  @Test
  void importAll_withoutExports_shouldFail() throws IOException {
    var result = runner(false).importAll();

    assertThat(result.files()).isZero();
    assertThat(result.exitCode()).isEqualTo(1);
  }

  @Test
  void run_withKafkaInputEnabled_shouldRefuseToStart() throws IOException {
    copyFixture("export.xlsx");

    assertThatThrownBy(() -> runner(true).run(new DefaultApplicationArguments()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("KAFKA_INPUT_ENABLED=false");
    verify(streamBridge, never()).send(any(), any());
  }
}
