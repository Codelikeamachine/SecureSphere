package com.securesphere.repository;

import com.securesphere.model.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {
    @Query("select p.id from Project p")
    List<Long> findAllProjectIds();
    Page<Project> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<Project> findByIdInOrderByCreatedAtDesc(Collection<Long> ids);

    List<Project> findAllByOrderByCreatedAtDesc();

    List<Project> findAllByOrganizationIdOrderByCreatedAtDesc(Long organizationId);

    List<Project> findByIdInAndOrganizationIdOrderByCreatedAtDesc(Collection<Long> ids, Long organizationId);

    Optional<Project> findByIdAndOrganizationId(Long id, Long organizationId);

    Optional<Project> findById(Long id);

    boolean existsByNameIgnoreCase(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :id")
    Optional<Project> lockById(@Param("id") Long id);
}
