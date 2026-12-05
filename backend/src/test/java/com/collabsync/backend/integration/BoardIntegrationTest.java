package com.collabsync.backend.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BoardIntegrationTest extends IntegrationTest {

    private TestUser alice;
    private long projectId;

    @BeforeEach
    void createProject() throws Exception {
        alice = signup("alice");
        projectId = read(perform(post("/api/projects"), alice, Map.of("name", "Board"))).get("id").asLong();
    }

    @Test
    void dragAndDropReordersCardsWithinAndAcrossColumns() throws Exception {
        JsonNode a = createTask("A");
        JsonNode b = createTask("B");
        JsonNode c = createTask("C");
        assertThat(column("TODO")).containsExactly("A", "B", "C");

        move(c, "TODO", 0);
        assertThat(column("TODO")).containsExactly("C", "A", "B");

        move(fetch(a), "IN_PROGRESS", 0);
        move(fetch(b), "IN_PROGRESS", 0);
        assertThat(column("TODO")).containsExactly("C");
        assertThat(column("IN_PROGRESS")).containsExactly("B", "A");
    }

    @Test
    void staleEditsAreRejectedWithConflict() throws Exception {
        JsonNode task = createTask("Shared card");
        long version = task.get("version").asLong();

        perform(patch("/api/tasks/{id}", task.get("id").asLong()), alice,
                Map.of("priority", "HIGH", "version", version))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(version + 1));

        // A second client still holding the old version must not overwrite the change.
        perform(patch("/api/tasks/{id}", task.get("id").asLong()), alice,
                Map.of("priority", "LOW", "version", version))
                .andExpect(status().isConflict());
        perform(get("/api/tasks/{id}", task.get("id").asLong()), alice, null)
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void filtersBySearchTextAndStatus() throws Exception {
        createTask("Fix login bug");
        createTask("Write docs");
        perform(get("/api/projects/{id}/tasks", projectId).param("q", "LOGIN"), alice, null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Fix login bug"));
        perform(get("/api/projects/{id}/tasks", projectId).param("status", "DONE"), alice, null)
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private JsonNode createTask(String title) throws Exception {
        return read(perform(post("/api/projects/{id}/tasks", projectId), alice, Map.of("title", title))
                .andExpect(status().isCreated()));
    }

    private JsonNode fetch(JsonNode task) throws Exception {
        return read(perform(get("/api/tasks/{id}", task.get("id").asLong()), alice, null));
    }

    private void move(JsonNode task, String status, int index) throws Exception {
        perform(post("/api/tasks/{id}/move", task.get("id").asLong()), alice,
                Map.of("status", status, "index", index, "version", task.get("version").asLong()))
                .andExpect(status().isOk());
    }

    private List<String> column(String status) throws Exception {
        JsonNode page = read(perform(get("/api/projects/{id}/tasks", projectId).param("status", status), alice, null));
        List<String> titles = new ArrayList<>();
        page.get("content").forEach(t -> titles.add(t.get("title").asText()));
        return titles;
    }
}
