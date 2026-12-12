package com.securesphere.repository;

import com.securesphere.model.Dependency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface DependencyRepository extends JpaRepository<Dependency, Long> {
    Optional<Dependency> findByGroupIdAndArtifactIdAndVersion(String groupId, String artifactId, String version);
    boolean existsByGroupIdAndArtifactIdAndVersion(String groupId, String artifactId, String version);
    List<Dependency> findByGroupIdAndArtifactIdOrderByVersionAsc(String groupId, String artifactId);
    @Query("""
        select d from Dependency d
        where lower(concat(d.groupId, ':', d.artifactId, ':', d.version)) like lower(concat('%', :keyword, '%'))
    """)
    List<Dependency> search(String keyword);
}

