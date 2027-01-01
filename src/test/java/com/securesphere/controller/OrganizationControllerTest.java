package com.securesphere.controller;

import com.securesphere.dto.MembershipAddRequest;
import com.securesphere.dto.MembershipRoleRequest;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ConflictException;
import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.AppUser;
import com.securesphere.model.MembershipRole;
import com.securesphere.model.Organization;
import com.securesphere.model.OrganizationMembership;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.repository.OrganizationMembershipRepository;
import com.securesphere.repository.OrganizationRepository;
import com.securesphere.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrganizationControllerTest {
    private AppUserRepository users;
    private OrganizationMembershipRepository memberships;
    private OrganizationRepository organizations;
    private AuditService audit;
    private OrganizationController controller;
    private Organization organization;
    private AppUser ownerUser;
    private AppUser targetUser;
    private OrganizationMembership owner;

    @BeforeEach
    void setUp() {
        users = mock(AppUserRepository.class);
        memberships = mock(OrganizationMembershipRepository.class);
        organizations = mock(OrganizationRepository.class);
        audit = mock(AuditService.class);
        controller = new OrganizationController(users, memberships, organizations, audit);
        organization = Organization.builder().id(10L).name("Acme").build();
        ownerUser = appUser(1L, "owner", "owner@example.test");
        targetUser = appUser(2L, "developer", "dev@example.test");
        owner = membership(organization, ownerUser, MembershipRole.OWNER);
        when(users.findByUsername("owner")).thenReturn(Optional.of(ownerUser));
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(owner));
        when(organizations.lockById(10L)).thenReturn(Optional.of(organization));
        when(organizations.lockById(99L)).thenReturn(Optional.of(organization));
        when(memberships.save(any(OrganizationMembership.class))).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void ownerCanUpdateMemberRoleAndAuditChange() {
        OrganizationMembership target = membership(organization, targetUser, MembershipRole.DEVELOPER);
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(target));

        var dto = controller.updateMemberRole(principal("owner"), 10L, 2L,
                new MembershipRoleRequest(MembershipRole.SECURITY_ADMIN));

        assertEquals(MembershipRole.SECURITY_ADMIN, dto.getRole());
        assertEquals(2L, dto.getUserId());
        assertEquals("developer", dto.getUsername());
        verify(audit).log(ownerUser, "ORGANIZATION_MEMBER_ROLE_CHANGED", 
                "organization=10, member=2, from=DEVELOPER, to=SECURITY_ADMIN");
    }

    @Test
    void roleChangeRejectsMissingOrganizationMembershipAndUnauthorizedRoles() {
        when(organizations.lockById(11L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> controller.updateMemberRole(
                principal("owner"), 11L, 2L, new MembershipRoleRequest(MembershipRole.SECURITY)));
        assertThrows(AuthenticationException.class, () -> controller.updateMemberRole(
                null, 10L, 2L, new MembershipRoleRequest(MembershipRole.SECURITY)));

        when(users.findByUsername("viewer")).thenReturn(Optional.of(appUser(3L, "viewer", "v@example.test")));
        when(memberships.findByUserIdAndOrganizationId(3L, 10L)).thenReturn(Optional.of(
                membership(organization, appUser(3L, "viewer", "v@example.test"), MembershipRole.VIEWER)));
        assertThrows(AccessDeniedException.class, () -> controller.updateMemberRole(
                principal("viewer"), 10L, 2L, new MembershipRoleRequest(MembershipRole.DEVELOPER)));

        when(users.findByUsername("unknown")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> controller.updateMemberRole(
                principal("unknown"), 10L, 2L, new MembershipRoleRequest(MembershipRole.DEVELOPER)));
        when(memberships.findByUserIdAndOrganizationId(1L, 99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> controller.updateMemberRole(
                principal("owner"), 99L, 2L, new MembershipRoleRequest(MembershipRole.DEVELOPER)));
    }

    @Test
    void adminsCannotChangeOwnerOrGrantElevatedRoleAndLastOwnerCannotBeRemoved() {
        AppUser adminUser = appUser(4L, "admin", "admin@example.test");
        OrganizationMembership admin = membership(organization, adminUser, MembershipRole.ADMIN);
        when(users.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(memberships.findByUserIdAndOrganizationId(4L, 10L)).thenReturn(Optional.of(admin));
        OrganizationMembership targetOwner = membership(organization, targetUser, MembershipRole.OWNER);
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(targetOwner));
        assertThrows(AccessDeniedException.class, () -> controller.updateMemberRole(
                principal("admin"), 10L, 2L, new MembershipRoleRequest(MembershipRole.DEVELOPER)));

        OrganizationMembership targetDeveloper = membership(organization, targetUser, MembershipRole.DEVELOPER);
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(targetDeveloper));
        assertThrows(AccessDeniedException.class, () -> controller.updateMemberRole(
                principal("admin"), 10L, 2L, new MembershipRoleRequest(MembershipRole.ADMIN)));

        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(owner));
        when(memberships.countByOrganizationIdAndRole(10L, MembershipRole.OWNER)).thenReturn(1L);
        assertThrows(IllegalArgumentException.class, () -> controller.updateMemberRole(
                principal("owner"), 10L, 1L, new MembershipRoleRequest(MembershipRole.DEVELOPER)));
    }

    @Test
    void addingMemberTrimsEmailAndAllowsAdminSafeRoles() {
        AppUser adminUser = appUser(4L, "admin", "admin@example.test");
        OrganizationMembership admin = membership(organization, adminUser, MembershipRole.ADMIN);
        when(users.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(memberships.findByUserIdAndOrganizationId(4L, 10L)).thenReturn(Optional.of(admin));
        when(users.findByEmailIgnoreCase("dev@example.test")).thenReturn(Optional.of(targetUser));
        when(memberships.existsByUserIdAndOrganizationId(2L, 10L)).thenReturn(false);

        var dto = controller.addMember(principal("admin"), 10L,
                new MembershipAddRequest("  dev@example.test ", MembershipRole.DEVELOPER));

        assertEquals(2L, dto.getUserId());
        assertEquals(MembershipRole.DEVELOPER, dto.getRole());
        verify(users).findByEmailIgnoreCase("dev@example.test");
        verify(audit).log(adminUser, "ORGANIZATION_MEMBER_ADDED", "organization=10, member=2, role=DEVELOPER");
    }

    @Test
    void addingMemberRejectsUnauthorizedRoleUnknownUserAndDuplicate() {
        AppUser adminUser = appUser(4L, "admin", "admin@example.test");
        OrganizationMembership admin = membership(organization, adminUser, MembershipRole.ADMIN);
        when(users.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(memberships.findByUserIdAndOrganizationId(4L, 10L)).thenReturn(Optional.of(admin));
        assertThrows(AccessDeniedException.class, () -> controller.addMember(principal("admin"), 10L,
                new MembershipAddRequest("dev@example.test", MembershipRole.ADMIN)));

        when(users.findByEmailIgnoreCase("missing@example.test")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> controller.addMember(principal("owner"), 10L,
                new MembershipAddRequest("missing@example.test", MembershipRole.VIEWER)));
        when(users.findByEmailIgnoreCase("dev@example.test")).thenReturn(Optional.of(targetUser));
        when(memberships.existsByUserIdAndOrganizationId(2L, 10L)).thenReturn(true);
        assertThrows(ConflictException.class, () -> controller.addMember(principal("owner"), 10L,
                new MembershipAddRequest("dev@example.test", MembershipRole.VIEWER)));
    }

    @Test
    void listingOrganizationMembershipsChecksAuthenticationAndMapsMemberships() {
        assertThrows(AuthenticationException.class, () -> controller.listMemberships(null));
        when(users.findByUsername("missing")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> controller.listMemberships(principal("missing")));
        when(memberships.findAllByUserIdOrderByCreatedAtAsc(1L)).thenReturn(List.of(owner));

        var result = controller.listMemberships(principal("owner"));

        assertEquals(1, result.size());
        assertEquals("Acme", result.get(0).getName());
        assertEquals(MembershipRole.OWNER, result.get(0).getRole());
    }

    @Test
    void listingMembersAllowsSecurityRolesAndRejectsOtherRoles() {
        assertThrows(AuthenticationException.class, () -> controller.listMembers(null, 10L));
        OrganizationMembership security = membership(organization, ownerUser, MembershipRole.SECURITY);
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(security));
        OrganizationMembership dev = membership(organization, targetUser, MembershipRole.DEVELOPER);
        when(memberships.findAllByOrganizationIdOrderByCreatedAtAsc(10L)).thenReturn(List.of(security, dev));

        var result = controller.listMembers(principal("owner"), 10L);

        assertEquals(2, result.size());
        assertEquals("dev@example.test", result.get(1).getEmail());
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(
                membership(organization, ownerUser, MembershipRole.DEVELOPER)));
        assertThrows(AccessDeniedException.class, () -> controller.listMembers(principal("owner"), 10L));
    }

    private static UserDetails principal(String username) {
        return User.withUsername(username).password("ignored").authorities("ROLE_USER").build();
    }

    private static AppUser appUser(Long id, String username, String email) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setUsername(username);
        user.setEmail(email);
        return user;
    }

    private static OrganizationMembership membership(Organization organization, AppUser user, MembershipRole role) {
        return OrganizationMembership.builder().organization(organization).user(user).role(role).build();
    }
}
