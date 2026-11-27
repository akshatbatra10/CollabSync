package com.collabsync.backend.service;

import com.collabsync.backend.domain.enums.ProjectRole;
import com.collabsync.backend.domain.model.ProjectMember;
import com.collabsync.backend.exception.ForbiddenException;
import com.collabsync.backend.exception.NotFoundException;
import com.collabsync.backend.repository.ProjectMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Central authorization for project-scoped resources. Non-members get 404 rather than 403 so the
 * API does not reveal which project IDs exist.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectAccessService {

    private final ProjectMemberRepository memberRepository;

    public ProjectMember requireRole(Long projectId, Long userId, ProjectRole required) {
        ProjectMember member = memberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new NotFoundException("Project not found"));
        if (!member.getRole().atLeast(required)) {
            throw new ForbiddenException("Requires " + required + " role in this project");
        }
        return member;
    }

    public ProjectMember requireMember(Long projectId, Long userId) {
        return requireRole(projectId, userId, ProjectRole.VIEWER);
    }
}
