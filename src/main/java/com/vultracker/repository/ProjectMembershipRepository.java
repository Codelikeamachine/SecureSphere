package com.vultracker.repository;

import com.vultracker.model.AppUser;
import com.vultracker.model.Project;
import com.vultracker.model.ProjectMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectMembershipRepository extends JpaRepository<ProjectMembership, Long> {
    List<ProjectMembership> findByUserOrderByCreatedAtDesc(AppUser user);

    boolean existsByUserAndProject(AppUser user, Project project);
}

