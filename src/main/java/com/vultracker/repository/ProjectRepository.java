package com.vultracker.repository;

import com.vultracker.model.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {
    Page<Project> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<Project> findByIdInOrderByCreatedAtDesc(Collection<Long> ids);

    List<Project> findAllByOrderByCreatedAtDesc();

    Optional<Project> findById(Long id);

    boolean existsByNameIgnoreCase(String name);
}

