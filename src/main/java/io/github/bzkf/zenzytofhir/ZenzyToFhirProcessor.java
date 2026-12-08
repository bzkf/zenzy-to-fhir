package io.github.bzkf.zenzytofhir;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.bzkf.zenzytofhir.mappings.ZenzyTherapieToFhirBundleMapper;
import io.github.bzkf.zenzytofhir.models.ZenzyTherapie;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import org.hl7.fhir.r4.model.Bundle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

@Service
public class ZenzyToFhirProcessor {
  private static final Logger LOG = LoggerFactory.getLogger(ZenzyToFhirProcessor.class);
  private ZenzyTherapieToFhirBundleMapper mapper;

  public ZenzyToFhirProcessor(ZenzyTherapieToFhirBundleMapper mapper) {
    super();
    this.mapper = mapper;
  }

  @Bean
  Function<Message<ZenzyTherapie>, Message<Bundle>> sink() {
    return message -> {
      if (message == null) {
        LOG.warn("message is null. Ignoring.");
        return null;
      }

      return process(message.getPayload()).orElse(null);
    };
  }

  /**
   * Maps one therapie record to a FHIR bundle message keyed by the bundle's id. Empty if the record
   * cannot be mapped.
   */
  public Optional<Message<Bundle>> process(ZenzyTherapie record) {
    // records read from an .xlsx export have no AUTONR or THERAPIENUMMER
    try (var _ = MDC.putCloseable("herstellungsId", record.herstellungsId());
        var _ = MDC.putCloseable("autoNr", Objects.toString(record.autoNr(), null));
        var _ =
            MDC.putCloseable("therapieNummer", Objects.toString(record.therapieNummer(), null))) {
      LOG.debug(
          "Processing single therapie record {}", kv("herstellungsId", record.herstellungsId()));
      return mapper
          .map(record)
          .map(
              bundle ->
                  MessageBuilder.withPayload(bundle)
                      .setHeader(KafkaHeaders.KEY, bundle.getId())
                      .build());
    }
  }
}
