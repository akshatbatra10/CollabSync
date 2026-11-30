package com.collabsync.backend.service;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.domain.enums.ProjectRole;
import com.collabsync.backend.domain.model.Comment;
import com.collabsync.backend.domain.model.ProjectMember;
import com.collabsync.backend.domain.model.Task;
import com.collabsync.backend.dto.CommentDtos.CommentRequest;
import com.collabsync.backend.dto.CommentDtos.CommentResponse;
import com.collabsync.backend.dto.PageResponse;
import com.collabsync.backend.events.EventPublisher;
import com.collabsync.backend.exception.ForbiddenException;
import com.collabsync.backend.exception.NotFoundException;
import com.collabsync.backend.repository.CommentRepository;
import com.collabsync.backend.repository.ProjectMemberRepository;
import com.collabsync.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CommentService {

    private static final int PREVIEW_LENGTH = 80;

    private final CommentRepository commentRepository;
    private final ProjectMemberRepository memberRepository;
    private final TaskService taskService;
    private final ProjectAccessService access;
    private final UserService userService;
    private final EventPublisher events;

    @Transactional(readOnly = true)
    public PageResponse<CommentResponse> list(AuthUser me, Long taskId, Pageable pageable) {
        Task task = taskService.load(taskId);
        access.requireMember(task.getProject().getId(), me.id());
        return PageResponse.of(commentRepository.findByTaskId(taskId, pageable), CommentResponse::from);
    }

    /**
     * Notifies people who care about the task (assignee and creator) and, separately, anyone
     * @mentioned. Mentions only resolve to project members, so they cannot leak project content.
     */
    @Transactional
    public CommentResponse add(AuthUser me, Long taskId, CommentRequest request) {
        Task task = taskService.load(taskId);
        Long projectId = task.getProject().getId();
        access.requireRole(projectId, me.id(), ProjectRole.CONTRIBUTOR);

        Comment comment = commentRepository.save(new Comment(task, userService.getById(me.id()),
                request.content().trim()));

        Set<String> mentioned = MentionParser.usernames(comment.getContent());
        List<Long> mentionedIds = mentioned.isEmpty() ? List.of()
                : memberRepository.findByProjectIdOrderByJoinedAtAsc(projectId).stream()
                .map(ProjectMember::getUser)
                .filter(u -> mentioned.contains(u.getUsername().toLowerCase()))
                .map(u -> u.getId())
                .toList();

        Set<Long> watchers = new LinkedHashSet<>();
        if (task.getAssignee() != null) {
            watchers.add(task.getAssignee().getId());
        }
        watchers.add(task.getCreatedBy().getId());
        mentionedIds.forEach(watchers::remove);

        Map<String, Object> data = Map.of("commentId", comment.getId(), "preview", preview(comment.getContent()));
        events.publish(EventType.COMMENT_ADDED, projectId, taskId, me, watchers,
                me.username() + " commented on \"" + task.getTitle() + "\"", data);
        if (!mentionedIds.isEmpty()) {
            events.publish(EventType.USER_MENTIONED, projectId, taskId, me, mentionedIds,
                    me.username() + " mentioned you on \"" + task.getTitle() + "\"", data);
        }
        return CommentResponse.from(comment);
    }

    /** Authors can delete their own comments; project admins can delete any. */
    @Transactional
    public void delete(AuthUser me, Long commentId) {
        Comment comment = commentRepository.findWithTaskById(commentId)
                .orElseThrow(() -> new NotFoundException("Comment not found"));
        ProjectMember member = access.requireMember(comment.getTask().getProject().getId(), me.id());
        boolean author = comment.getAuthor().getId().equals(me.id());
        if (!author && !member.getRole().atLeast(ProjectRole.ADMIN)) {
            throw new ForbiddenException("You can only delete your own comments");
        }
        commentRepository.delete(comment);
    }

    private static String preview(String content) {
        return content.length() <= PREVIEW_LENGTH ? content : content.substring(0, PREVIEW_LENGTH - 1) + "…";
    }
}
