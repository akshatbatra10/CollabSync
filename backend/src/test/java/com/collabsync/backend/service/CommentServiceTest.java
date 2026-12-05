package com.collabsync.backend.service;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.domain.enums.ProjectRole;
import com.collabsync.backend.domain.model.Comment;
import com.collabsync.backend.domain.model.Project;
import com.collabsync.backend.domain.model.ProjectMember;
import com.collabsync.backend.domain.model.Task;
import com.collabsync.backend.domain.model.User;
import com.collabsync.backend.dto.CommentDtos.CommentRequest;
import com.collabsync.backend.events.EventPublisher;
import com.collabsync.backend.repository.CommentRepository;
import com.collabsync.backend.repository.ProjectMemberRepository;
import com.collabsync.backend.security.AuthUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    CommentRepository commentRepository;
    @Mock
    ProjectMemberRepository memberRepository;
    @Mock
    TaskService taskService;
    @Mock
    ProjectAccessService access;
    @Mock
    UserService userService;
    @Mock
    EventPublisher events;
    @InjectMocks
    CommentService commentService;

    @Test
    void mentionedMembersGetAMentionAndOtherWatchersGetACommentNotification() {
        User alice = user(1L, "alice");
        User bob = user(2L, "bob");
        User carol = user(3L, "carol");
        Project project = new Project("Website", null, alice);
        ReflectionTestUtils.setField(project, "id", 10L);
        Task task = new Task(project, "Fix login", alice);
        ReflectionTestUtils.setField(task, "id", 100L);
        task.setAssignee(bob);

        when(taskService.load(100L)).thenReturn(task);
        when(userService.getById(3L)).thenReturn(carol);
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 500L);
            return c;
        });
        when(memberRepository.findByProjectIdOrderByJoinedAtAsc(10L)).thenReturn(List.of(
                new ProjectMember(project, alice, ProjectRole.ADMIN),
                new ProjectMember(project, bob, ProjectRole.CONTRIBUTOR),
                new ProjectMember(project, carol, ProjectRole.CONTRIBUTOR)));

        // @mallory is not a member and must be ignored.
        commentService.add(new AuthUser(3L, "carol"), 100L, new CommentRequest("@Alice please check, cc @mallory"));

        verify(events).publish(eq(EventType.USER_MENTIONED), eq(10L), eq(100L), any(), eq(List.of(1L)),
                anyString(), anyMap());
        verify(events).publish(eq(EventType.COMMENT_ADDED), eq(10L), eq(100L), any(),
                argThat(ids -> Set.copyOf(ids).equals(Set.of(2L))), anyString(), anyMap());
    }

    private static User user(Long id, String username) {
        User user = new User(username, username + "@example.com", username, "hash");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
