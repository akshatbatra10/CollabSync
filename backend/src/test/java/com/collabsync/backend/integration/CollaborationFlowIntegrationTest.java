package com.collabsync.backend.integration;

import com.collabsync.backend.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End to end: REST call -> outbox -> Kafka -> consumer -> notification inbox. */
class CollaborationFlowIntegrationTest extends IntegrationTest {

    @Autowired
    OutboxEventRepository outboxRepository;

    @Test
    void assignmentAndMentionReachTheRightInboxesThroughKafka() throws Exception {
        TestUser alice = signup("alice");
        TestUser bob = signup("bob");

        long projectId = read(perform(post("/api/projects"), alice, Map.of("name", "Launch"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.myRole").value("ADMIN"))).get("id").asLong();

        perform(post("/api/projects/{id}/members", projectId), alice, Map.of("username", bob.username()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CONTRIBUTOR"));

        JsonNode task = read(perform(post("/api/projects/{id}/tasks", projectId), alice,
                Map.of("title", "Write release notes", "assigneeId", bob.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assignee.username").value(bob.username())));
        long taskId = task.get("id").asLong();

        perform(post("/api/tasks/{id}/comments", taskId), bob,
                Map.of("content", "Draft is ready, @" + alice.username() + " please review"))
                .andExpect(status().isCreated());

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            JsonNode bobInbox = read(perform(get("/api/notifications"), bob, null).andExpect(status().isOk()));
            assertThat(bobInbox.findValuesAsText("type")).contains("MEMBER_ADDED", "TASK_ASSIGNED");

            JsonNode aliceInbox = read(perform(get("/api/notifications"), alice, null).andExpect(status().isOk()));
            assertThat(aliceInbox.findValuesAsText("type")).containsExactly("USER_MENTIONED");
        });

        perform(get("/api/notifications/unread-count"), alice, null)
                .andExpect(jsonPath("$.unread").value(1));
        perform(post("/api/notifications/read-all"), alice, null).andExpect(status().isOk());
        perform(get("/api/notifications/unread-count"), alice, null)
                .andExpect(jsonPath("$.unread").value(0));

        await().atMost(Duration.ofSeconds(10))
                .until(() -> outboxRepository.countByPublishedAtIsNull() == 0);
    }

    @Test
    void projectListShowsCountsAndOnlyMyProjects() throws Exception {
        TestUser owner = signup("owner");
        TestUser stranger = signup("stranger");
        long projectId = read(perform(post("/api/projects"), owner, Map.of("name", "Mine"))).get("id").asLong();
        perform(post("/api/projects/{id}/tasks", projectId), owner, Map.of("title", "one"));
        perform(post("/api/projects/{id}/tasks", projectId), owner, Map.of("title", "two", "status", "DONE"));

        perform(get("/api/projects"), owner, null)
                .andExpect(jsonPath("$[0].openTaskCount").value(1))
                .andExpect(jsonPath("$[0].memberCount").value(1));
        perform(get("/api/projects"), stranger, null)
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unassigningAndLeavingClearsAssignments() throws Exception {
        TestUser alice = signup("alice");
        TestUser bob = signup("bob");
        long projectId = read(perform(post("/api/projects"), alice, Map.of("name", "P"))).get("id").asLong();
        perform(post("/api/projects/{id}/members", projectId), alice, Map.of("username", bob.username()));
        JsonNode task = read(perform(post("/api/projects/{id}/tasks", projectId), alice,
                Map.of("title", "t", "assigneeId", bob.id())));

        perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/api/projects/{p}/members/{u}", projectId, bob.id()), bob, null)
                .andExpect(status().isNoContent());

        perform(get("/api/tasks/{id}", task.get("id").asLong()), alice, null)
                .andExpect(jsonPath("$.assignee").doesNotExist())
                .andExpect(jsonPath("$.version").value(task.get("version").asLong() + 1));
        perform(put("/api/tasks/{id}/assignee", task.get("id").asLong()), alice,
                Map.of("assigneeId", bob.id(), "version", task.get("version").asLong() + 1))
                .andExpect(status().isBadRequest());
    }
}
