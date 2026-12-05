package com.collabsync.backend.integration;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthorizationIntegrationTest extends IntegrationTest {

    @Test
    void requestsWithoutATokenGet401ProblemDetail() throws Exception {
        perform(get("/api/projects"), null, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void nonMembersCannotSeeThatAProjectExists() throws Exception {
        TestUser owner = signup("owner");
        TestUser outsider = signup("outsider");
        long projectId = read(perform(post("/api/projects"), owner, Map.of("name", "Secret"))).get("id").asLong();

        perform(get("/api/projects/{id}", projectId), outsider, null).andExpect(status().isNotFound());
        perform(get("/api/projects/{id}/tasks", projectId), outsider, null).andExpect(status().isNotFound());
    }

    @Test
    void viewersCanReadButNotWrite() throws Exception {
        TestUser owner = signup("owner");
        TestUser viewer = signup("viewer");
        long projectId = read(perform(post("/api/projects"), owner, Map.of("name", "Docs"))).get("id").asLong();
        perform(post("/api/projects/{id}/members", projectId), owner,
                Map.of("username", viewer.username(), "role", "VIEWER")).andExpect(status().isCreated());

        perform(get("/api/projects/{id}/tasks", projectId), viewer, null).andExpect(status().isOk());
        perform(post("/api/projects/{id}/tasks", projectId), viewer, Map.of("title", "nope"))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyTheOwnerCanDeleteAProjectAndTheOwnerCannotBeRemoved() throws Exception {
        TestUser owner = signup("owner");
        TestUser admin = signup("admin");
        long projectId = read(perform(post("/api/projects"), owner, Map.of("name", "Core"))).get("id").asLong();
        perform(post("/api/projects/{id}/members", projectId), owner,
                Map.of("username", admin.username(), "role", "ADMIN"));

        perform(delete("/api/projects/{id}", projectId), admin, null).andExpect(status().isForbidden());
        perform(delete("/api/projects/{p}/members/{u}", projectId, owner.id()), admin, null)
                .andExpect(status().isBadRequest());
        perform(delete("/api/projects/{id}", projectId), owner, null).andExpect(status().isNoContent());
        perform(get("/api/projects/{id}", projectId), owner, null).andExpect(status().isNotFound());
    }

    @Test
    void signupValidationAndDuplicateEmailsAreReported() throws Exception {
        perform(post("/api/auth/signup"), null, Map.of("username", "x", "email", "bad", "fullName", "", "password", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());

        TestUser user = signup("dup");
        perform(post("/api/auth/signup"), null, Map.of("username", "other_" + user.username(),
                "email", user.username() + "@example.com", "fullName", "Dup", "password", "long-enough-pw"))
                .andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameAnswer() throws Exception {
        TestUser user = signup("login");
        perform(post("/api/auth/login"), null, Map.of("email", user.username() + "@example.com", "password", "wrong-pass"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        perform(post("/api/auth/login"), null, Map.of("email", "nobody@example.com", "password", "wrong-pass"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }
}
