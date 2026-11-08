package com.collabsync.backend.repository;

import com.collabsync.backend.domain.model.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @EntityGraph(attributePaths = "author")
    Page<Comment> findByTaskId(Long taskId, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "task", "task.project"})
    Optional<Comment> findWithTaskById(Long id);
}
