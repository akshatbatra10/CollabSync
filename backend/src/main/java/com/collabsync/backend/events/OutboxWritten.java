package com.collabsync.backend.events;

/** Spring application event: an outbox row was written in the current transaction. */
public record OutboxWritten() {
}
