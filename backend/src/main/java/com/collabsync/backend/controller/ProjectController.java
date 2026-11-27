package com.collabsync.backend.controller;

import com.collabsync.backend.dto.ProjectDtos.AddMemberRequest;
import com.collabsync.backend.dto.ProjectDtos.MemberResponse;
import com.collabsync.backend.dto.ProjectDtos.ProjectRequest;
import com.collabsync.backend.dto.ProjectDtos.ProjectResponse;
import com.collabsync.backend.dto.ProjectDtos.UpdateMemberRoleRequest;
import com.collabsync.backend.security.AuthUser;
import com.collabsync.backend.service.ProjectService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Projects")
@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody ProjectRequest request) {
        return projectService.create(me, request);
    }

    @GetMapping
    public List<ProjectResponse> listMine(@AuthenticationPrincipal AuthUser me) {
        return projectService.listMine(me);
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId) {
        return projectService.get(me, projectId);
    }

    @PutMapping("/{projectId}")
    public ProjectResponse update(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId,
                                  @Valid @RequestBody ProjectRequest request) {
        return projectService.update(me, projectId, request);
    }

    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId) {
        projectService.delete(me, projectId);
    }

    @GetMapping("/{projectId}/members")
    public List<MemberResponse> members(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId) {
        return projectService.members(me, projectId);
    }

    @PostMapping("/{projectId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse addMember(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId,
                                    @Valid @RequestBody AddMemberRequest request) {
        return projectService.addMember(me, projectId, request);
    }

    @PatchMapping("/{projectId}/members/{userId}")
    public MemberResponse changeRole(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId,
                                     @PathVariable Long userId, @Valid @RequestBody UpdateMemberRoleRequest request) {
        return projectService.changeRole(me, projectId, userId, request.role());
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId,
                             @PathVariable Long userId) {
        projectService.removeMember(me, projectId, userId);
    }
}
