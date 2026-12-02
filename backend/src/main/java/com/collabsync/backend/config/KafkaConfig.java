package com.collabsync.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Slf4j
@Configuration
public class KafkaConfig {

    public static final String DLT_SUFFIX = ".DLT";

    @Bean
    NewTopic eventsTopic(AppProperties properties) {
        return TopicBuilder.name(properties.kafka().eventsTopic())
                .partitions(properties.kafka().partitions())
                .replicas(1)
                .build();
    }

    /** Same partition count as the source topic: the recoverer keeps the original partition. */
    @Bean
    NewTopic eventsDeadLetterTopic(AppProperties properties) {
        return TopicBuilder.name(properties.kafka().eventsTopic() + DLT_SUFFIX)
                .partitions(properties.kafka().partitions())
                .replicas(1)
                .build();
    }

    /**
     * Retries a failing record with exponential backoff (1s, 2s, 4s), then parks it on the
     * dead-letter topic so one bad message cannot block its partition.
     */
    @Bean
    CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template) {
        var recoverer = new DeadLetterPublishingRecoverer(template);
        var backOff = new ExponentialBackOff(1_000L, 2.0);
        backOff.setMaxAttempts(3);
        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Retrying record {}-{}@{} (attempt {}): {}", record.topic(), record.partition(),
                        record.offset(), attempt, ex.getMessage()));
        return handler;
    }
}
