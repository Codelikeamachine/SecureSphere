package com.vultracker.service;

import com.vultracker.dto.ProjectRequest;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ResourceNotFoundException;
import com.vultracker.model.AppUser;
import com.vultracker.model.MembershipRole;
import com.vultracker.model.Organization;
import com.vultracker.model.OrganizationMembership;
import com.vultracker.model.Role;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.repository.OrganizationMembershipRepository;
import com.vultracker.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProjectTenantIsolationTest {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Test
    void productAccessIsLimitedToOrganizationMembershipAndRole() {
        Organization northstar = saveOrganization("Northstar");
        Organization contoso = saveOrganization("Contoso");
        AppUser owner = saveUser("owner-northstar");
        AppUser developer = saveUser("developer-northstar");
        AppUser otherTenantUser = saveUser("owner-contoso");
        addMembership(owner, northstar, MembershipRole.OWNER);
        addMembership(developer, northstar, MembershipRole.DEVELOPER);
        addMembership(otherTenantUser, contoso, MembershipRole.OWNER);

        ProjectRequest productRequest = ProjectRequest.builder()
                .organizationId(northstar.getId())
                .name("Customer Portal")
                .build();
        var product = projectService.createProject(owner, productRequest);

        assertEquals(1, projectService.listProjects(owner, northstar.getId()).size());
        assertEquals(0, projectService.listProjects(developer, northstar.getId()).size());
        projectService.assignUserToProject(owner, developer, product.getId());
        assertEquals(1, projectService.listProjects(developer, northstar.getId()).size());
        assertThrows(ResourceNotFoundException.class,
                () -> projectService.getProjectOrThrow(otherTenantUser, product.getId()));
        assertThrows(ResourceNotFoundException.class,
                () -> projectService.listProjects(otherTenantUser, northstar.getId()));
        assertThrows(AuthenticationException.class,
                () -> projectService.createProject(developer, productRequest));
    }

    private Organization saveOrganization(String name) {
        return organizationRepository.save(Organization.builder().name(name).build());
    }

    private AppUser saveUser(String username) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setPasswordHash("test-hash");
        user.setRole(Role.VIEWER);
        return userRepository.save(user);
    }

    private void addMembership(AppUser user, Organization organization, MembershipRole role) {
        membershipRepository.save(OrganizationMembership.builder()
                .user(user)
                .organization(organization)
                .role(role)
                .build());
    }
}
