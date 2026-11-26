package com.collabsync.backend.dto;

import com.collabsync.backend.domain.model.User;

import java.time.Instant;

public final class UserDtos {

    private UserDtos() {
    }

    /** Compact reference to a user, embedded in tasks, comments and members. */
    public record UserSummary(Long id, String username, String fullName) {
        public static UserSummary from(User user) {
            return user == null ? null : new UserSummary(user.getId(), user.getUsername(), user.getFullName());
        }
    }

    public record UserResponse(Long id, String username, String email, String fullName, Instant createdAt) {
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(),
                    user.getCreatedAt());
        }
    }
}
