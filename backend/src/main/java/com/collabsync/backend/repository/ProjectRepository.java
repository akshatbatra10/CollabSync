package com.collabsync.backend.repository;

import com.collabsync.backend.domain.model.Project;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    /** Projects the user belongs to, with the owner fetched in the same query (no N+1). */
    @EntityGraph(attributePaths = "owner")
    @Query("""
            select p from Project p
            where exists (select 1 from ProjectMember m where m.project = p and m.user.id = :userId)
            order by p.createdAt desc
            """)
    List<Project> findAllForMember(Long userId);
}
