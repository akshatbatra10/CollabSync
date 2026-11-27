package com.collabsync.backend.service;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.domain.enums.ProjectRole;
import com.collabsync.backend.domain.model.Project;
import com.collabsync.backend.domain.model.ProjectMember;
import com.collabsync.backend.domain.model.User;
import com.collabsync.backend.dto.ProjectDtos.AddMemberRequest;
import com.collabsync.backend.dto.ProjectDtos.MemberResponse;
import com.collabsync.backend.dto.ProjectDtos.ProjectRequest;
import com.collabsync.backend.dto.ProjectDtos.ProjectResponse;
import com.collabsync.backend.dto.UserDtos.UserSummary;
import com.collabsync.backend.events.EventPublisher;
import com.collabsync.backend.exception.BadRequestException;
import com.collabsync.backend.exception.ConflictException;
import com.collabsync.backend.exception.ForbiddenException;
import com.collabsync.backend.exception.NotFoundException;
import com.collabsync.backend.repository.CountByProject;
import com.collabsync.backend.repository.ProjectMemberRepository;
import com.collabsync.backend.repository.ProjectRepository;
import com.collabsync.backend.repository.TaskRepository;
import com.collabsync.backend.repository.UserRepository;
import com.collabsync.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final ProjectAccessService access;
    private final EventPublisher events;

    @Transactional
    public ProjectResponse create(AuthUser me, ProjectRequest request) {
        User owner = userRepository.getReferenceById(me.id());
        Project project = projectRepository.save(new Project(request.name().trim(), request.description(), owner));
        return toResponse(project, ProjectRole.ADMIN, 1, 0);
    }

    /**
     * Dashboard cards. Four queries regardless of how many projects the user has: projects with
     * owners, the caller's roles, member counts and open-task counts.
     */
    @Transactional(readOnly = true)
    public List<ProjectResponse> listMine(AuthUser me) {
        List<Project> projects = projectRepository.findAllForMember(me.id());
        if (projects.isEmpty()) {
            return List.of();
        }
        List<Long> ids = projects.stream().map(Project::getId).toList();
        Map<Long, ProjectRole> roles = memberRepository.findByUserIdAndProjectIdIn(me.id(), ids).stream()
                .collect(Collectors.toMap(m -> m.getProject().getId(), ProjectMember::getRole));
        Map<Long, Long> members = toMap(memberRepository.countByProjectIds(ids));
        Map<Long, Long> openTasks = toMap(taskRepository.countOpenByProjectIds(ids));
        return projects.stream()
                .map(p -> toResponse(p, roles.get(p.getId()), members.getOrDefault(p.getId(), 0L),
                        openTasks.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(AuthUser me, Long projectId) {
        ProjectMember member = access.requireMember(projectId, me.id());
        return toResponse(member.getProject(), member.getRole(), projectId);
    }

    @Transactional
    public ProjectResponse update(AuthUser me, Long projectId, ProjectRequest request) {
        ProjectMember member = access.requireRole(projectId, me.id(), ProjectRole.ADMIN);
        Project project = member.getProject();
        project.setName(request.name().trim());
        project.setDescription(request.description());
        events.publish(EventType.PROJECT_UPDATED, projectId, null, me, List.of(),
                me.username() + " updated project \"" + project.getName() + "\"",
                Map.of("name", project.getName()));
        return toResponse(project, member.getRole(), projectId);
    }

    @Transactional
    public void delete(AuthUser me, Long projectId) {
        Project project = access.requireMember(projectId, me.id()).getProject();
        if (!project.isOwnedBy(me.id())) {
            throw new ForbiddenException("Only the project owner can delete it");
        }
        List<Long> memberIds = memberRepository.findUserIdsByProjectId(projectId);
        events.publish(EventType.PROJECT_DELETED, projectId, null, me, memberIds,
                me.username() + " deleted project \"" + project.getName() + "\"", Map.of());
        projectRepository.delete(project);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> members(AuthUser me, Long projectId) {
        access.requireMember(projectId, me.id());
        return memberRepository.findByProjectIdOrderByJoinedAtAsc(projectId).stream()
                .map(MemberResponse::from)
                .toList();
    }

    @Transactional
    public MemberResponse addMember(AuthUser me, Long projectId, AddMemberRequest request) {
        Project project = access.requireRole(projectId, me.id(), ProjectRole.ADMIN).getProject();
        User user = userRepository.findByUsernameIgnoreCase(request.username().trim())
                .orElseThrow(() -> new NotFoundException("No user named " + request.username()));
        if (memberRepository.existsByProjectIdAndUserId(projectId, user.getId())) {
            throw new ConflictException(user.getUsername() + " is already a member");
        }
        ProjectRole role = request.role() != null ? request.role() : ProjectRole.CONTRIBUTOR;
        ProjectMember member = memberRepository.save(new ProjectMember(project, user, role));
        events.publish(EventType.MEMBER_ADDED, projectId, null, me, List.of(user.getId()),
                me.username() + " added you to \"" + project.getName() + "\" as " + role.name().toLowerCase(),
                Map.of("userId", user.getId(), "role", role.name()));
        return MemberResponse.from(member);
    }

    @Transactional
    public MemberResponse changeRole(AuthUser me, Long projectId, Long userId, ProjectRole role) {
        Project project = access.requireRole(projectId, me.id(), ProjectRole.ADMIN).getProject();
        if (project.isOwnedBy(userId)) {
            throw new BadRequestException("The owner's role cannot be changed");
        }
        ProjectMember member = memberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new NotFoundException("Member not found"));
        member.setRole(role);
        events.publish(EventType.MEMBER_ROLE_CHANGED, projectId, null, me, List.of(userId),
                me.username() + " made you " + role.name().toLowerCase() + " in \"" + project.getName() + "\"",
                Map.of("userId", userId, "role", role.name()));
        return MemberResponse.from(member);
    }

    /** Admins can remove anyone except the owner; any member can remove themselves (leave). */
    @Transactional
    public void removeMember(AuthUser me, Long projectId, Long userId) {
        boolean leaving = me.id().equals(userId);
        Project project = (leaving
                ? access.requireMember(projectId, me.id())
                : access.requireRole(projectId, me.id(), ProjectRole.ADMIN)).getProject();
        if (project.isOwnedBy(userId)) {
            throw new BadRequestException("The owner cannot be removed from the project");
        }
        ProjectMember member = memberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new NotFoundException("Member not found"));
        project.getMembers().remove(member);
        taskRepository.unassignAll(projectId, userId);
        String message = leaving
                ? me.username() + " left \"" + project.getName() + "\""
                : me.username() + " removed you from \"" + project.getName() + "\"";
        events.publish(EventType.MEMBER_REMOVED, projectId, null, me, leaving ? List.of() : List.of(userId),
                message, Map.of("userId", userId));
    }

    private ProjectResponse toResponse(Project project, ProjectRole myRole, Long projectId) {
        List<Long> ids = List.of(projectId);
        long members = toMap(memberRepository.countByProjectIds(ids)).getOrDefault(projectId, 0L);
        long open = toMap(taskRepository.countOpenByProjectIds(ids)).getOrDefault(projectId, 0L);
        return toResponse(project, myRole, members, open);
    }

    private static ProjectResponse toResponse(Project p, ProjectRole myRole, long members, long openTasks) {
        return new ProjectResponse(p.getId(), p.getName(), p.getDescription(), UserSummary.from(p.getOwner()),
                myRole, members, openTasks, p.getCreatedAt(), p.getUpdatedAt());
    }

    private static Map<Long, Long> toMap(List<CountByProject> counts) {
        return counts.stream().collect(Collectors.toMap(CountByProject::getProjectId, CountByProject::getTotal,
                (a, b) -> a, java.util.HashMap::new));
    }
}
