package com.collabsync.backend.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, Kafka kafka, Outbox outbox) {

    public record Jwt(@NotBlank String secret, @Positive long expiration) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Kafka(@NotBlank String eventsTopic, @Positive int partitions) {
    }

    public record Outbox(@Positive long pollIntervalMs, @Positive int batchSize, @Positive int retentionDays) {
    }
}
