package com.collabsync.backend.repository;

import com.collabsync.backend.domain.model.ProjectMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    Optional<ProjectMember> findByProjectIdAndUserId(Long projectId, Long userId);

    boolean existsByProjectIdAndUserId(Long projectId, Long userId);

    @EntityGraph(attributePaths = "user")
    List<ProjectMember> findByProjectIdOrderByJoinedAtAsc(Long projectId);

    @Query("select m.user.id from ProjectMember m where m.project.id = :projectId")
    List<Long> findUserIdsByProjectId(Long projectId);

    @Query("select m from ProjectMember m where m.user.id = :userId and m.project.id in :projectIds")
    List<ProjectMember> findByUserIdAndProjectIdIn(Long userId, Collection<Long> projectIds);

    /** One grouped query for all project cards instead of one count per project. */
    @Query("""
            select m.project.id as projectId, count(m) as total
            from ProjectMember m where m.project.id in :projectIds
            group by m.project.id
            """)
    List<CountByProject> countByProjectIds(Collection<Long> projectIds);
}
