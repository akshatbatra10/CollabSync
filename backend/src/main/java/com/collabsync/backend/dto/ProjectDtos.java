package com.collabsync.backend.dto;

import com.collabsync.backend.domain.enums.ProjectRole;
import com.collabsync.backend.domain.model.ProjectMember;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record ProjectRequest(@NotBlank @Size(max = 120) String name, @Size(max = 2000) String description) {
    }

    public record ProjectResponse(Long id, String name, String description, UserDtos.UserSummary owner,
                                  ProjectRole myRole, long memberCount, long openTaskCount,
                                  Instant createdAt, Instant updatedAt) {
    }

    public record AddMemberRequest(@NotBlank String username, ProjectRole role) {
    }

    public record UpdateMemberRoleRequest(@NotNull ProjectRole role) {
    }

    public record MemberResponse(Long userId, String username, String fullName, String email,
                                 ProjectRole role, boolean owner, Instant joinedAt) {
        public static MemberResponse from(ProjectMember member) {
            var user = member.getUser();
            return new MemberResponse(user.getId(), user.getUsername(), user.getFullName(), user.getEmail(),
                    member.getRole(), member.getProject().isOwnedBy(user.getId()), member.getJoinedAt());
        }
    }
}
