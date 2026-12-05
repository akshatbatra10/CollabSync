package com.collabsync.backend.service;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.domain.enums.ProjectRole;
import com.collabsync.backend.domain.enums.TaskStatus;
import com.collabsync.backend.domain.model.Project;
import com.collabsync.backend.domain.model.ProjectMember;
import com.collabsync.backend.domain.model.Task;
import com.collabsync.backend.domain.model.User;
import com.collabsync.backend.dto.TaskDtos.AssignTaskRequest;
import com.collabsync.backend.dto.TaskDtos.MoveTaskRequest;
import com.collabsync.backend.events.EventPublisher;
import com.collabsync.backend.exception.BadRequestException;
import com.collabsync.backend.exception.ConflictException;
import com.collabsync.backend.repository.ProjectMemberRepository;
import com.collabsync.backend.repository.TaskRepository;
import com.collabsync.backend.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    TaskRepository taskRepository;
    @Mock
    ProjectMemberRepository memberRepository;
    @Mock
    ProjectAccessService access;
    @Mock
    UserService userService;
    @Mock
    EventPublisher events;
    @InjectMocks
    TaskService taskService;

    private final AuthUser alice = new AuthUser(1L, "alice");
    private User aliceUser;
    private User bob;
    private Project project;
    private Task task;

    @BeforeEach
    void setUp() {
        aliceUser = user(1L, "alice");
        bob = user(2L, "bob");
        project = new Project("Website", null, aliceUser);
        ReflectionTestUtils.setField(project, "id", 10L);
        task = new Task(project, "Fix login", aliceUser);
        ReflectionTestUtils.setField(task, "id", 100L);
        task.setPosition(1024);
    }

    @Test
    void staleVersionIsRejectedWithConflict() {
        ReflectionTestUtils.setField(task, "version", 3L);
        when(taskRepository.findWithDetailsById(100L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> taskService.move(alice, 100L, new MoveTaskRequest(TaskStatus.DONE, 0, 2L)))
                .isInstanceOf(ConflictException.class);
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    void moveBetweenTwoCardsTakesTheMidpointAndNotifiesAssignee() {
        task.setAssignee(bob);
        when(taskRepository.findWithDetailsById(100L)).thenReturn(Optional.of(task));
        when(taskRepository.findByProjectIdAndStatusOrderByPositionAsc(10L, TaskStatus.IN_PROGRESS))
                .thenReturn(List.of(card(201L, 1000), card(202L, 3000)));

        var result = taskService.move(alice, 100L, new MoveTaskRequest(TaskStatus.IN_PROGRESS, 1, 0L));

        assertThat(result.status()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(result.position()).isEqualTo(2000.0);
        verify(events).publish(eq(EventType.TASK_MOVED), eq(10L), eq(100L), eq(alice), eq(List.of(2L)),
                anyString(), anyMap());
    }

    @Test
    void exhaustedPrecisionRenumbersTheColumn() {
        Task first = card(201L, 1.0);
        Task second = card(202L, Math.nextUp(1.0));
        when(taskRepository.findWithDetailsById(100L)).thenReturn(Optional.of(task));
        when(taskRepository.findByProjectIdAndStatusOrderByPositionAsc(10L, TaskStatus.TODO))
                .thenReturn(List.of(first, second));

        var result = taskService.move(alice, 100L, new MoveTaskRequest(TaskStatus.TODO, 1, 0L));

        assertThat(first.getPosition()).isEqualTo(1024.0);
        assertThat(second.getPosition()).isEqualTo(2048.0);
        assertThat(result.position()).isEqualTo(1536.0);
    }

    @Test
    void viewersCannotBeAssigned() {
        when(taskRepository.findWithDetailsById(100L)).thenReturn(Optional.of(task));
        when(memberRepository.findByProjectIdAndUserId(10L, 2L))
                .thenReturn(Optional.of(new ProjectMember(project, bob, ProjectRole.VIEWER)));

        assertThatThrownBy(() -> taskService.assign(alice, 100L, new AssignTaskRequest(2L, 0L)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Viewers");
    }

    @Test
    void assigningPublishesTaskAssignedToTheAssignee() {
        when(taskRepository.findWithDetailsById(100L)).thenReturn(Optional.of(task));
        when(memberRepository.findByProjectIdAndUserId(10L, 2L))
                .thenReturn(Optional.of(new ProjectMember(project, bob, ProjectRole.CONTRIBUTOR)));

        var result = taskService.assign(alice, 100L, new AssignTaskRequest(2L, 0L));

        assertThat(result.assignee().username()).isEqualTo("bob");
        verify(events).publish(eq(EventType.TASK_ASSIGNED), eq(10L), eq(100L), eq(alice), eq(List.of(2L)),
                anyString(), anyMap());
    }

    private Task card(Long id, double position) {
        Task card = new Task(project, "card " + id, aliceUser);
        ReflectionTestUtils.setField(card, "id", id);
        card.setPosition(position);
        return card;
    }

    private static User user(Long id, String username) {
        User user = new User(username, username + "@example.com", username, "hash");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
