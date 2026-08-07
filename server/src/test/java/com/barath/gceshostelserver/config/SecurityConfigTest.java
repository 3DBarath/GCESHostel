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

    /** Mirrors the hierarchy string literally defined in SecurityConfig.roleHierarchy(). */
    private final RoleHierarchy roleHierarchy = RoleHierarchyImpl.fromHierarchy(
            "DEV_ADMIN > HEAD\n" +
            "HEAD > STAFF_ADMIN\n" +
            "STAFF_ADMIN > HEAD_DEPT\n" +
            "STAFF_WARDEN > HEAD_DEPT\n" +
            "STAFF_MAINTENANCE > HEAD_DEPT\n" +
            "STAFF_MESS > HEAD_DEPT\n" +
            "HEAD_DEPT > NORMAL\n" +
            "NORMAL > NONE");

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
        for (String role : new String[]{"STAFF_WARDEN", "STAFF_MAINTENANCE", "STAFF_MESS"}) {
            assertImplies(role, "HEAD_DEPT");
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

    private void assertImplies(String reachable, String implied) {
        boolean found = roleHierarchy.getReachableGrantedAuthorities(
                        Collections.singletonList(new SimpleGrantedAuthority(reachable)))
                .stream().map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals(implied));
        assertTrue(found, "Hierarchy should let " + reachable + " act as " + implied);
    }
}