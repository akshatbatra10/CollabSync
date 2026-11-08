package com.collabsync.backend.repository;

import com.collabsync.backend.domain.enums.TaskStatus;
import com.collabsync.backend.domain.model.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    @Override
    @EntityGraph(attributePaths = {"assignee", "createdBy"})
    Page<Task> findAll(Specification<Task> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"project", "assignee", "createdBy"})
    Optional<Task> findWithDetailsById(Long id);

    /** Cards of one board column, in display order. */
    List<Task> findByProjectIdAndStatusOrderByPositionAsc(Long projectId, TaskStatus status);

    @Query("select max(t.position) from Task t where t.project.id = :projectId and t.status = :status")
    Optional<Double> findMaxPosition(Long projectId, TaskStatus status);

    /** Bulk unassign when a member leaves; bumps the version so stale clients get a 409. */
    @Modifying
    @Query("""
            update Task t set t.assignee = null, t.version = t.version + 1
            where t.project.id = :projectId and t.assignee.id = :userId
            """)
    int unassignAll(Long projectId, Long userId);

    @Query("""
            select t.project.id as projectId, count(t) as total
            from Task t where t.project.id in :projectIds and t.status <> com.collabsync.backend.domain.enums.TaskStatus.DONE
            group by t.project.id
            """)
    List<CountByProject> countOpenByProjectIds(Collection<Long> projectIds);
}
