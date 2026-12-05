package com.collabsync.backend.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * With the safety-net poll pushed out to a minute, events must still flow promptly: the relay
 * is woken by the committing transaction itself.
 */
@TestPropertySource(properties = "app.outbox.poll-interval-ms=60000")
class OutboxWakeUpIntegrationTest extends IntegrationTest {

    @Test
    void eventsArePublishedRightAfterCommitWithoutWaitingForThePoll() throws Exception {
        TestUser alice = signup("alice");
        TestUser bob = signup("bob");
        long projectId = read(perform(post("/api/projects"), alice, Map.of("name", "Fast"))).get("id").asLong();

        perform(post("/api/projects/{id}/members", projectId), alice, Map.of("username", bob.username()));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            JsonNode inbox = read(perform(get("/api/notifications"), bob, null));
            assertThat(inbox.findValuesAsText("type")).contains("MEMBER_ADDED");
        });
    }
}
