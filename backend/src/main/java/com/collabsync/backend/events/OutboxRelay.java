package com.collabsync.backend.events;

import com.collabsync.backend.config.AppProperties;
import com.collabsync.backend.domain.model.OutboxEvent;
import com.collabsync.backend.repository.OutboxEventRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Moves committed outbox rows to Kafka.
 *
 * <p>A run is triggered right after any transaction that wrote an event commits, so delivery
 * does not wait for a timer. A periodic poll is the safety net for rows left behind by a crash
 * or a Kafka outage. All runs go through one worker thread, which keeps this instance's
 * publishes in commit order.
 *
 * <p>Delivery is at-least-once: a crash after the send but before the commit republishes the
 * row, which consumers absorb because they are idempotent.
 */
@Slf4j
@Component
public class OutboxRelay {

    private static final long SEND_TIMEOUT_SECONDS = 5;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final AppProperties properties;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final Counter published;
    private final Counter failed;
    private final ExecutorService worker =
            Executors.newSingleThreadExecutor(r -> new Thread(r, "outbox-relay"));
    private final AtomicBoolean runRequested = new AtomicBoolean();

    public OutboxRelay(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate,
                       AppProperties properties, Clock clock, PlatformTransactionManager transactionManager,
                       MeterRegistry registry) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
        this.published = Counter.builder("outbox.events.published").register(registry);
        this.failed = Counter.builder("outbox.events.failed").register(registry);
        Gauge.builder("outbox.events.pending", repository, OutboxEventRepository::countByPublishedAtIsNull)
                .register(registry);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOutboxWritten(OutboxWritten event) {
        requestRun();
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms}")
    public void poll() {
        requestRun();
    }

    /** Coalesces triggers: at most one run is queued while another is in progress. */
    private void requestRun() {
        if (runRequested.compareAndSet(false, true)) {
            worker.execute(this::drain);
        }
    }

    private void drain() {
        runRequested.set(false);
        try {
            int batchSize = properties.outbox().batchSize();
            Integer sent;
            do {
                sent = transaction.execute(status -> relayBatch());
            } while (sent != null && sent == batchSize);
        } catch (RuntimeException e) {
            log.error("Outbox relay run failed", e);
        }
    }

    /** Publishes one batch in the caller's transaction and returns how many rows were sent. */
    int relayBatch() {
        List<OutboxEvent> batch = repository.lockNextBatch(properties.outbox().batchSize());
        int sent = 0;
        for (OutboxEvent event : batch) {
            try {
                kafkaTemplate.send(properties.kafka().eventsTopic(), event.getPartitionKey(), event.getPayload())
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                event.markPublished(clock.instant());
                published.increment();
                sent++;
            } catch (Exception e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                event.recordFailure(e.getMessage());
                failed.increment();
                log.warn("Outbox publish failed for event {} (attempt {}): {}", event.getId(),
                        event.getAttempts(), e.getMessage());
                // Stop here so later events for the same project are not published out of order.
                break;
            }
        }
        return sent;
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void purgePublished() {
        int deleted = repository.deletePublishedBefore(
                clock.instant().minus(Duration.ofDays(properties.outbox().retentionDays())));
        if (deleted > 0) {
            log.info("Purged {} published outbox events", deleted);
        }
    }

    @PreDestroy
    void shutdown() throws InterruptedException {
        worker.shutdown();
        worker.awaitTermination(SEND_TIMEOUT_SECONDS * 2, TimeUnit.SECONDS);
    }
}
