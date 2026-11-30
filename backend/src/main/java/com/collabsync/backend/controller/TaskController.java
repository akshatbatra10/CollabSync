package com.collabsync.backend.controller;

import com.collabsync.backend.domain.enums.TaskPriority;
import com.collabsync.backend.domain.enums.TaskStatus;
import com.collabsync.backend.dto.PageResponse;
import com.collabsync.backend.dto.TaskDtos.AssignTaskRequest;
import com.collabsync.backend.dto.TaskDtos.CreateTaskRequest;
import com.collabsync.backend.dto.TaskDtos.MoveTaskRequest;
import com.collabsync.backend.dto.TaskDtos.TaskResponse;
import com.collabsync.backend.dto.TaskDtos.UpdateTaskRequest;
import com.collabsync.backend.security.AuthUser;
import com.collabsync.backend.service.TaskService;
import com.collabsync.backend.service.TaskService.TaskFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tasks")
@RestController
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @Operation(summary = "List or filter a project's tasks (board order by default)")
    @GetMapping("/api/projects/{projectId}/tasks")
    public PageResponse<TaskResponse> list(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId,
                                           @RequestParam(required = false) TaskStatus status,
                                           @RequestParam(required = false) TaskPriority priority,
                                           @RequestParam(required = false) Long assigneeId,
                                           @RequestParam(required = false) String q,
                                           @PageableDefault(size = 50, sort = "position",
                                                   direction = Sort.Direction.ASC) Pageable pageable) {
        return taskService.list(me, projectId, new TaskFilter(status, priority, assigneeId, q), pageable);
    }

    @PostMapping("/api/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@AuthenticationPrincipal AuthUser me, @PathVariable Long projectId,
                               @Valid @RequestBody CreateTaskRequest request) {
        return taskService.create(me, projectId, request);
    }

    @GetMapping("/api/tasks/{taskId}")
    public TaskResponse get(@AuthenticationPrincipal AuthUser me, @PathVariable Long taskId) {
        return taskService.get(me, taskId);
    }

    @PatchMapping("/api/tasks/{taskId}")
    public TaskResponse update(@AuthenticationPrincipal AuthUser me, @PathVariable Long taskId,
                               @Valid @RequestBody UpdateTaskRequest request) {
        return taskService.update(me, taskId, request);
    }

    @PutMapping("/api/tasks/{taskId}/assignee")
    public TaskResponse assign(@AuthenticationPrincipal AuthUser me, @PathVariable Long taskId,
                               @Valid @RequestBody AssignTaskRequest request) {
        return taskService.assign(me, taskId, request);
    }

    @Operation(summary = "Move a card to a column and index (drag and drop)")
    @PostMapping("/api/tasks/{taskId}/move")
    public TaskResponse move(@AuthenticationPrincipal AuthUser me, @PathVariable Long taskId,
                             @Valid @RequestBody MoveTaskRequest request) {
        return taskService.move(me, taskId, request);
    }

    @DeleteMapping("/api/tasks/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long taskId) {
        taskService.delete(me, taskId);
    }
}
