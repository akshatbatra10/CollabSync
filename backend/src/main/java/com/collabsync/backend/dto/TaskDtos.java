package com.collabsync.backend.dto;

import com.collabsync.backend.domain.enums.TaskPriority;
import com.collabsync.backend.domain.enums.TaskStatus;
import com.collabsync.backend.domain.model.Task;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public final class TaskDtos {

    private TaskDtos() {
    }

    public record CreateTaskRequest(@NotBlank @Size(max = 200) String title,
                                    @Size(max = 10000) String description,
                                    TaskStatus status,
                                    TaskPriority priority,
                                    Long assigneeId,
                                    LocalDate dueDate) {
    }

    /** Partial update. Null fields are left unchanged; {@code version} guards against lost updates. */
    public record UpdateTaskRequest(@Size(min = 1, max = 200) String title,
                                    @Size(max = 10000) String description,
                                    TaskPriority priority,
                                    LocalDate dueDate,
                                    boolean clearDueDate,
                                    @NotNull Long version) {
    }

    /** {@code assigneeId = null} unassigns the task. */
    public record AssignTaskRequest(Long assigneeId, @NotNull Long version) {
    }

    /** Drop a card into {@code status} at {@code index} (0 = top of the column). */
    public record MoveTaskRequest(@NotNull TaskStatus status, @NotNull @Min(0) Integer index,
                                  @NotNull Long version) {
    }

    public record TaskResponse(Long id, Long projectId, String title, String description, TaskStatus status,
                               TaskPriority priority, double position, UserDtos.UserSummary assignee,
                               UserDtos.UserSummary createdBy, LocalDate dueDate, long version,
                               Instant createdAt, Instant updatedAt) {
        public static TaskResponse from(Task task) {
            return new TaskResponse(task.getId(), task.getProject().getId(), task.getTitle(),
                    task.getDescription(), task.getStatus(), task.getPriority(), task.getPosition(),
                    UserDtos.UserSummary.from(task.getAssignee()), UserDtos.UserSummary.from(task.getCreatedBy()),
                    task.getDueDate(), task.getVersion(), task.getCreatedAt(), task.getUpdatedAt());
        }
    }
}
