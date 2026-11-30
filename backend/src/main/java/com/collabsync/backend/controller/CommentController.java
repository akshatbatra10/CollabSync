package com.collabsync.backend.controller;

import com.collabsync.backend.dto.CommentDtos.CommentRequest;
import com.collabsync.backend.dto.CommentDtos.CommentResponse;
import com.collabsync.backend.dto.PageResponse;
import com.collabsync.backend.security.AuthUser;
import com.collabsync.backend.service.CommentService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Comments")
@RestController
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @GetMapping("/api/tasks/{taskId}/comments")
    public PageResponse<CommentResponse> list(@AuthenticationPrincipal AuthUser me, @PathVariable Long taskId,
                                              @PageableDefault(size = 50, sort = "createdAt",
                                                      direction = Sort.Direction.ASC) Pageable pageable) {
        return commentService.list(me, taskId, pageable);
    }

    @PostMapping("/api/tasks/{taskId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse add(@AuthenticationPrincipal AuthUser me, @PathVariable Long taskId,
                               @Valid @RequestBody CommentRequest request) {
        return commentService.add(me, taskId, request);
    }

    @DeleteMapping("/api/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long commentId) {
        commentService.delete(me, commentId);
    }
}
