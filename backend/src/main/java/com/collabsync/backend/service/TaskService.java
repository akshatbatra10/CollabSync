package com.collabsync.backend.service;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.domain.enums.ProjectRole;
import com.collabsync.backend.domain.enums.TaskPriority;
import com.collabsync.backend.domain.enums.TaskStatus;
import com.collabsync.backend.domain.model.Project;
import com.collabsync.backend.domain.model.Task;
import com.collabsync.backend.domain.model.User;
import com.collabsync.backend.dto.PageResponse;
import com.collabsync.backend.dto.TaskDtos.AssignTaskRequest;
import com.collabsync.backend.dto.TaskDtos.CreateTaskRequest;
import com.collabsync.backend.dto.TaskDtos.MoveTaskRequest;
import com.collabsync.backend.dto.TaskDtos.TaskResponse;
import com.collabsync.backend.dto.TaskDtos.UpdateTaskRequest;
import com.collabsync.backend.events.EventPublisher;
import com.collabsync.backend.exception.BadRequestException;
import com.collabsync.backend.exception.ConflictException;
import com.collabsync.backend.exception.NotFoundException;
import com.collabsync.backend.repository.ProjectMemberRepository;
import com.collabsync.backend.repository.TaskRepository;
import com.collabsync.backend.repository.TaskSpecifications;
import com.collabsync.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAccessService access;
    private final UserService userService;
    private final EventPublisher events;

    public record TaskFilter(TaskStatus status, TaskPriority priority, Long assigneeId, String q) {
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> list(AuthUser me, Long projectId, TaskFilter filter, Pageable pageable) {
        access.requireMember(projectId, me.id());
        Specification<Task> spec = Specification.allOf(
                TaskSpecifications.inProject(projectId),
                TaskSpecifications.hasStatus(filter.status()),
                TaskSpecifications.hasPriority(filter.priority()),
                TaskSpecifications.assignedTo(filter.assigneeId()),
                TaskSpecifications.matches(filter.q()));
        return PageResponse.of(taskRepository.findAll(spec, pageable), TaskResponse::from);
    }

    @Transactional(readOnly = true)
    public TaskResponse get(AuthUser me, Long taskId) {
        Task task = load(taskId);
        access.requireMember(task.getProject().getId(), me.id());
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse create(AuthUser me, Long projectId, CreateTaskRequest request) {
        Project project = access.requireRole(projectId, me.id(), ProjectRole.CONTRIBUTOR).getProject();
        Task task = new Task(project, request.title().trim(), userService.getById(me.id()));
        task.setDescription(request.description());
        task.setStatus(Objects.requireNonNullElse(request.status(), TaskStatus.TODO));
        task.setPriority(Objects.requireNonNullElse(request.priority(), TaskPriority.MEDIUM));
        task.setDueDate(request.dueDate());
        task.setPosition(taskRepository.findMaxPosition(projectId, task.getStatus())
                .map(max -> max + PositionCalculator.STEP)
                .orElse(PositionCalculator.STEP));
        if (request.assigneeId() != null) {
            task.setAssignee(requireAssignable(projectId, request.assigneeId()));
        }
        taskRepository.saveAndFlush(task);

        events.publish(EventType.TASK_CREATED, projectId, task.getId(), me, List.of(),
                me.username() + " created \"" + task.getTitle() + "\"", taskData(task));
        if (task.getAssignee() != null) {
            publishAssigned(me, task);
        }
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse update(AuthUser me, Long taskId, UpdateTaskRequest request) {
        Task task = loadForEdit(me, taskId, request.version());
        if (request.title() != null) {
            task.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            task.setDescription(request.description());
        }
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        if (request.clearDueDate()) {
            task.setDueDate(null);
        } else if (request.dueDate() != null) {
            task.setDueDate(request.dueDate());
        }
        taskRepository.saveAndFlush(task);
        events.publish(EventType.TASK_UPDATED, task.getProject().getId(), taskId, me, assigneeOf(task),
                me.username() + " updated \"" + task.getTitle() + "\"", taskData(task));
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse assign(AuthUser me, Long taskId, AssignTaskRequest request) {
        Task task = loadForEdit(me, taskId, request.version());
        Long projectId = task.getProject().getId();
        User previous = task.getAssignee();
        User next = request.assigneeId() == null ? null : requireAssignable(projectId, request.assigneeId());
        if (Objects.equals(idOf(previous), idOf(next))) {
            return TaskResponse.from(task);
        }
        task.setAssignee(next);
        taskRepository.saveAndFlush(task);
        if (next != null) {
            publishAssigned(me, task);
        } else {
            events.publish(EventType.TASK_UPDATED, projectId, taskId, me, List.of(previous.getId()),
                    me.username() + " unassigned you from \"" + task.getTitle() + "\"", taskData(task));
        }
        return TaskResponse.from(task);
    }

    /**
     * Drag-and-drop on the board. The server computes the position from the current column
     * contents, so two clients dropping cards at once cannot corrupt the ordering.
     */
    @Transactional
    public TaskResponse move(AuthUser me, Long taskId, MoveTaskRequest request) {
        Task task = loadForEdit(me, taskId, request.version());
        Long projectId = task.getProject().getId();
        TaskStatus from = task.getStatus();

        List<Task> column = new ArrayList<>(
                taskRepository.findByProjectIdAndStatusOrderByPositionAsc(projectId, request.status()));
        column.removeIf(t -> t.getId().equals(taskId));
        double position = PositionCalculator.positionAt(column.stream().map(Task::getPosition).toList(),
                request.index());
        if (Double.isNaN(position)) {
            // Neighbours ran out of precision: renumber the column once, then insert.
            for (int i = 0; i < column.size(); i++) {
                column.get(i).setPosition(PositionCalculator.rebalancedPosition(i));
            }
            position = PositionCalculator.positionAt(column.stream().map(Task::getPosition).toList(),
                    request.index());
        }
        task.setStatus(request.status());
        task.setPosition(position);
        taskRepository.saveAndFlush(task);

        Map<String, Object> data = taskData(task);
        data.put("fromStatus", from.name());
        String message = from == request.status()
                ? me.username() + " reordered \"" + task.getTitle() + "\""
                : me.username() + " moved \"" + task.getTitle() + "\" to " + label(request.status());
        events.publish(EventType.TASK_MOVED, projectId, taskId, me,
                from == request.status() ? List.of() : assigneeOf(task), message, data);
        return TaskResponse.from(task);
    }

    @Transactional
    public void delete(AuthUser me, Long taskId) {
        Task task = load(taskId);
        Long projectId = task.getProject().getId();
        access.requireRole(projectId, me.id(), ProjectRole.CONTRIBUTOR);
        events.publish(EventType.TASK_DELETED, projectId, taskId, me, assigneeOf(task),
                me.username() + " deleted \"" + task.getTitle() + "\"", Map.of("title", task.getTitle()));
        taskRepository.delete(task);
    }

    Task load(Long taskId) {
        return taskRepository.findWithDetailsById(taskId)
                .orElseThrow(() -> new NotFoundException("Task not found"));
    }

    /**
     * Loads a task for modification and rejects stale writes: the client must send the version it
     * last saw. JPA's {@code @Version} then also catches races between two concurrent requests.
     */
    private Task loadForEdit(AuthUser me, Long taskId, Long expectedVersion) {
        Task task = load(taskId);
        access.requireRole(task.getProject().getId(), me.id(), ProjectRole.CONTRIBUTOR);
        if (expectedVersion != null && expectedVersion != task.getVersion()) {
            throw new ConflictException("This task was changed by someone else. Reload and try again.");
        }
        return task;
    }

    private User requireAssignable(Long projectId, Long userId) {
        var member = memberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new BadRequestException("Assignee must be a project member"));
        if (!member.getRole().atLeast(ProjectRole.CONTRIBUTOR)) {
            throw new BadRequestException("Viewers cannot be assigned tasks");
        }
        return member.getUser();
    }

    private void publishAssigned(AuthUser me, Task task) {
        events.publish(EventType.TASK_ASSIGNED, task.getProject().getId(), task.getId(), me,
                List.of(task.getAssignee().getId()),
                me.username() + " assigned you \"" + task.getTitle() + "\"", taskData(task));
    }

    private static List<Long> assigneeOf(Task task) {
        return task.getAssignee() == null ? List.of() : List.of(task.getAssignee().getId());
    }

    private static Long idOf(User user) {
        return user == null ? null : user.getId();
    }

    private static Map<String, Object> taskData(Task task) {
        Map<String, Object> data = new HashMap<>();
        data.put("title", task.getTitle());
        data.put("status", task.getStatus().name());
        data.put("priority", task.getPriority().name());
        data.put("position", task.getPosition());
        data.put("version", task.getVersion());
        data.put("assigneeId", idOf(task.getAssignee()));
        return data;
    }

    private static String label(TaskStatus status) {
        return switch (status) {
            case TODO -> "To do";
            case IN_PROGRESS -> "In progress";
            case IN_REVIEW -> "In review";
            case DONE -> "Done";
        };
    }
}
