package com.barath.gceshostelserver.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Role-hierarchy rules used by {@link SecurityConfig} (kept as a plain unit test
 * so it mirrors on the documented vanish relationship without booting a servlet context).
 *
 * <p>Covers WF-NEG-* privilege rules: a higher role can act as every lower role.</p>
 */
@Tag("security")
class SecurityConfigTest {

    /** The hierarchy SecurityConfig actually registers. */
    private final RoleHierarchy roleHierarchy = new SecurityConfig(
            org.mockito.Mockito.mock(com.barath.gceshostelserver.security.JwtAuthenticationFilter.class),
            org.mockito.Mockito.mock(com.barath.gceshostelserver.repository.UserRepository.class)
    ).roleHierarchy();

    @Test
    @DisplayName("DEV_ADMIN can act as every role down to NONE")
    void devAdminReachesAll() {
        assertImplies("DEV_ADMIN", "HEAD");
        assertImplies("DEV_ADMIN", "HEAD_DEPT");
        assertImplies("DEV_ADMIN", "NORMAL");
        assertImplies("DEV_ADMIN", "NONE");
    }

    @Test
    @DisplayName("STAFF_ADMIN exceeds HEAD_DEPT over to NONE")
    void staffAdminReachesHeadDept() {
        assertImplies("STAFF_ADMIN", "HEAD_DEPT");
        assertImplies("STAFF_ADMIN", "NORMAL");
        assertImplies("STAFF_ADMIN", "NONE");
    }

    @Test
    @DisplayName("Every staff grade exceeds HEAD_DEPT")
    void allStaffReachHeadDept() {
        for (String role : new String[]{"STAFF_WARDEN", "STAFF_MESS"}) {
            assertImplies(role, "HEAD_DEPT");
        }
    }

    @Test
    @DisplayName("Student roles never inherit hostel office authority")
    void studentRolesNeverReachOffice() {
        for (String role : new String[]{"HEAD", "HEAD_DEPT", "NORMAL", "NONE"}) {
            assertDoesNotImply(role, "STAFF_ADMIN");
            assertDoesNotImply(role, "DEV_ADMIN");
        }
        assertImplies("HEAD", "HEAD_DEPT");
    }

    @Test
    @DisplayName("The office does not inherit the Hostel Rep's student controls")
    void officeIsNotHead() {
        assertDoesNotImply("STAFF_ADMIN", "HEAD");
        assertImplies("DEV_ADMIN", "STAFF_ADMIN");
    }

    @Test
    @DisplayName("Maintenance and electrician staff inherit no student or admin role")
    void tradeStaffInheritNothing() {
        for (String role : new String[]{"STAFF_MAINTENANCE", "STAFF_ELECTRICIAN", "STAFF_NORMAL"}) {
            assertDoesNotImply(role, "HEAD_DEPT");
            assertDoesNotImply(role, "NORMAL");
        }
    }

    @Test
    @DisplayName("NORMAL implies NONE")
    void normalImpliesNone() {
        assertImplies("NORMAL", "NONE");
    }

    @Test
    @DisplayName("NONE does not imply any higher role")
    void noneReachesNothing() {
        boolean found = roleHierarchy.getReachableGrantedAuthorities(
                        Collections.singletonList(new SimpleGrantedAuthority("NONE")))
                .stream().map(GrantedAuthority::getAuthority)
                .anyMatch(a -> !a.equals("NONE"));
        assertFalse(found, "NONE must not inherit any role privileges");
    }

    private void assertDoesNotImply(String role, String other) {
        boolean found = roleHierarchy.getReachableGrantedAuthorities(
                        Collections.singletonList(new SimpleGrantedAuthority(role)))
                .stream().map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals(other));
        assertFalse(found, role + " must not act as " + other);
    }

    private void assertImplies(String reachable, String implied) {
        boolean found = roleHierarchy.getReachableGrantedAuthorities(
                        Collections.singletonList(new SimpleGrantedAuthority(reachable)))
                .stream().map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals(implied));
        assertTrue(found, "Hierarchy should let " + reachable + " act as " + implied);
    }
}