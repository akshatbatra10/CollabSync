package com.collabsync.backend.dto;

import com.collabsync.backend.domain.model.Comment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class CommentDtos {

    private CommentDtos() {
    }

    public record CommentRequest(@NotBlank @Size(max = 5000) String content) {
    }

    public record CommentResponse(Long id, Long taskId, UserDtos.UserSummary author, String content,
                                  Instant createdAt) {
        public static CommentResponse from(Comment comment) {
            return new CommentResponse(comment.getId(), comment.getTask().getId(),
                    UserDtos.UserSummary.from(comment.getAuthor()), comment.getContent(), comment.getCreatedAt());
        }
    }
}
