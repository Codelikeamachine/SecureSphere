package com.securesphere.service;

import com.securesphere.dto.ProjectDTO;
import com.securesphere.dto.ProjectRequest;
import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ConflictException;
import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.AppUser;
import com.securesphere.model.MembershipRole;
import com.securesphere.model.OrganizationMembership;
import com.securesphere.model.Project;
import com.securesphere.repository.ProjectRepository;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.repository.OrganizationMembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AppUserRepository appUserRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final AuditService auditService;

    public ProjectService(
            ProjectRepository projectRepository,
            AppUserRepository appUserRepository,
            OrganizationMembershipRepository membershipRepository,
            AuditService auditService
    ) {
        this.projectRepository = projectRepository;
        this.appUserRepository = appUserRepository;
        this.membershipRepository = membershipRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ProjectDTO> listProjects(AppUser user, Long organizationId) {
        AppUser managedUser = requireManagedUser(user);
        OrganizationMembership membership = requireMembership(managedUser.getId(), organizationId);
        List<Project> projects;
        if (canManageProducts(membership.getRole())) {
            projects = projectRepository.findAllByOrganizationIdOrderByCreatedAtDesc(
                    membership.getOrganization().getId());
        } else {
            List<Long> assignedProjectIds = managedUser.getProjects().stream()
                    .filter(project -> project.getOrganization().getId().equals(membership.getOrganization().getId()))
                    .map(Project::getId)
                    .toList();
            projects = projectRepository.findByIdInAndOrganizationIdOrderByCreatedAtDesc(
                    assignedProjectIds, membership.getOrganization().getId());
        }
        return projects.stream().map(this::toDto).toList();
    }

    @Transactional
    public ProjectDTO createProject(AppUser user, ProjectRequest request) {
        AppUser managedUser = requireManagedUser(user);
        OrganizationMembership membership = requireMembership(managedUser.getId(), request.getOrganizationId());
        if (!canManageProducts(membership.getRole())) {
            throw new AuthenticationException("Only organization administrators can create products");
        }
        String normalizedName = request.getName().trim();
        if (projectRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ConflictException("A product with this name already exists");
        }

        Project project = projectRepository.save(Project.builder()
                .name(normalizedName)
                .description(normalize(request.getDescription()))
                .organization(membership.getOrganization())
                .build());

        // Add the creator to the project
        managedUser.getProjects().add(project);
        appUserRepository.save(managedUser);

        return toDto(project);
    }

    @Transactional(readOnly = true)
    public Project getProjectOrThrow(AppUser user, Long projectId) {
        AppUser managedUser = requireManagedUser(user);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        OrganizationMembership membership = membershipRepository
                .findByUserIdAndOrganizationId(managedUser.getId(), project.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (canManageProducts(membership.getRole()) || managedUser.getProjects().contains(project)) {
            return project;
        }
        throw new ResourceNotFoundException("Project not found");
    }

    @Transactional(readOnly = true)
    public List<DependencyInputDTO> mergeManualInventory(AppUser user, Long projectId,
                                                          List<DependencyInputDTO> additions) {
        Project project = getProjectOrThrow(user, projectId);
        Map<String, DependencyInputDTO> inventory = new LinkedHashMap<>();
        project.getDependencies().stream()
                .map(dependency -> DependencyInputDTO.builder()
                        .groupId(dependency.getGroupId())
                        .artifactId(dependency.getArtifactId())
                        .version(dependency.getVersion())
                        .build())
                .forEach(item -> inventory.put(inventoryKey(item), item));
        additions.stream().filter(java.util.Objects::nonNull)
                .forEach(item -> inventory.put(inventoryKey(item), item));
        return List.copyOf(inventory.values());
    }

    private String inventoryKey(DependencyInputDTO item) {
        String ecosystem = item.getGroupId() == null ? "" : item.getGroupId().trim();
        String packageName = item.getArtifactId() == null ? "" : item.getArtifactId().trim();
        if (ecosystem.equalsIgnoreCase("maven")) {
            ecosystem = "maven";
        } else if (!ecosystem.equalsIgnoreCase("npm") && !ecosystem.equalsIgnoreCase("pypi")) {
            packageName = ecosystem + ":" + packageName;
            ecosystem = "maven";
        }
        return ecosystem.toLowerCase(Locale.ROOT) + ":" + packageName.toLowerCase(Locale.ROOT)
                + "@" + (item.getVersion() == null ? "" : item.getVersion().trim());
    }

    @Transactional
    public void assignUserToProject(AppUser actor, AppUser targetUser, Long projectId) {
        AppUser managedActor = requireManagedUser(actor);
        AppUser managedTargetUser = requireManagedUser(targetUser);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        OrganizationMembership actorMembership = membershipRepository
                .findByUserIdAndOrganizationId(managedActor.getId(), project.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!canManageProducts(actorMembership.getRole())) {
            throw new AuthenticationException("Only organization administrators can assign products");
        }
        membershipRepository.findByUserIdAndOrganizationId(managedTargetUser.getId(), project.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization member not found"));

        if (!managedTargetUser.getProjects().contains(project)) {
            managedTargetUser.getProjects().add(project);
            appUserRepository.save(managedTargetUser);
            auditService.log(managedActor, "PRODUCT_MEMBER_ASSIGNED",
                    "product=" + projectId + ", member=" + managedTargetUser.getId());
        }
    }

    @Transactional
    public void unassignUserFromProject(AppUser actor, Long targetUserId, Long projectId) {
        AppUser managedActor = requireManagedUser(actor);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        OrganizationMembership actorMembership = membershipRepository
                .findByUserIdAndOrganizationId(managedActor.getId(), project.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (!canManageProducts(actorMembership.getRole()))
            throw new org.springframework.security.access.AccessDeniedException("Product assignment management is not permitted");
        AppUser target = requireManagedUser(appUserRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization member not found")));
        membershipRepository.findByUserIdAndOrganizationId(target.getId(), project.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization member not found"));
        if (target.getProjects().remove(project)) {
            appUserRepository.save(target);
            auditService.log(managedActor, "PRODUCT_MEMBER_UNASSIGNED",
                    "product=" + projectId + ", member=" + target.getId());
        }
    }

    @Transactional(readOnly = true)
    public List<Long> assignedMemberIds(AppUser actor, Long projectId) {
        Project project = getProjectOrThrow(actor, projectId);
        OrganizationMembership membership = membershipRepository
                .findByUserIdAndOrganizationId(actor.getId(), project.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (!canManageProducts(membership.getRole()))
            throw new org.springframework.security.access.AccessDeniedException("Product assignment details are not permitted");
        return project.getUsers().stream().map(AppUser::getId).toList();
    }

    private AppUser requireManagedUser(AppUser user) {
        return appUserRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private OrganizationMembership requireMembership(Long userId, Long organizationId) {
        return (organizationId == null
                ? membershipRepository.findFirstByUserIdOrderByCreatedAtAsc(userId)
                : membershipRepository.findByUserIdAndOrganizationId(userId, organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Organization membership not found"));
    }

    private boolean canManageProducts(MembershipRole role) {
        return role == MembershipRole.OWNER
                || role == MembershipRole.ADMIN
                || role == MembershipRole.SECURITY_ADMIN
                || role == MembershipRole.SECURITY;
    }

    private ProjectDTO toDto(Project project) {
        return ProjectDTO.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .organizationId(project.getOrganization().getId())
                .organizationName(project.getOrganization().getName())
                .createdAt(project.getCreatedAt())
                .build();
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
