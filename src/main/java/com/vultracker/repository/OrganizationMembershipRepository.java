package com.vultracker.repository;

import com.vultracker.model.OrganizationMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;
import java.util.Optional;
import com.vultracker.model.MembershipRole;

public interface OrganizationMembershipRepository extends JpaRepository<OrganizationMembership, Long> {
    @EntityGraph(attributePaths = "organization")
    List<OrganizationMembership> findAllByUserIdOrderByCreatedAtAsc(Long userId);

    @EntityGraph(attributePaths = "user")
    List<OrganizationMembership> findAllByOrganizationIdOrderByCreatedAtAsc(Long organizationId);

    Optional<OrganizationMembership> findFirstByUserIdOrderByCreatedAtAsc(Long userId);

    Optional<OrganizationMembership> findByUserIdAndOrganizationId(Long userId, Long organizationId);

    boolean existsByUserIdAndOrganizationId(Long userId, Long organizationId);

    long countByOrganizationIdAndRole(Long organizationId, MembershipRole role);
}
