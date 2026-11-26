package com.barath.gceshostelserver.controller;

import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.repository.SessionRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.security.JwtUtils;
import com.barath.gceshostelserver.service.HostelSsoParams;
import com.barath.gceshostelserver.service.NoDuePortalSSOService;
import com.barath.gceshostelserver.service.SsoTicketService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ContextConfiguration(classes = {NoDuePortalSSOController.class})
@ExtendWith(SpringExtension.class)
class NoDuePortalSSOControllerTest {

    @Autowired
    private NoDuePortalSSOController controller;

    @MockitoBean
    private JwtUtils jwtUtils;

    @MockitoBean
    private NoDuePortalSSOService ssoService;

    @MockitoBean
    private SsoTicketService ssoTicketService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private SessionRepository sessionRepository;

    private final HostelSsoParams params =
            new HostelSsoParams("1700000000", "abcdefghijklmnopqrstuvwx", "warden01", "deadbeef");

    @Test
    @DisplayName("Missing token returns 401 and never builds an SSO link")
    void missingTokenReturnsUnauthorized() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.openNoDuePortal(null, null, new MockHttpServletRequest(), response);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Invalid token returns 401 and never builds an SSO link")
    void invalidTokenReturnsUnauthorized() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("bad_token")).thenReturn(false);

        controller.openNoDuePortal(null, "bad_token", new MockHttpServletRequest(), response);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Student token returns 403 and never builds an SSO link")
    void studentTokenReturnsForbidden() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("student_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("student_token")).thenReturn("s-1");
        StudentEntity student = new StudentEntity("s-1", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));

        controller.openNoDuePortal(null, "student_token", new MockHttpServletRequest(), response);

        assertEquals(403, response.getStatus());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Missing secret returns 503 and never builds an SSO link")
    void missingSecretReturnsServiceUnavailable() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("staff_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("staff_token")).thenReturn("warden01");
        StaffEntity staff = new StaffEntity("warden01", "Warden", "hash", "STAFF_ADMIN", null, null, null);
        when(userRepository.findById("warden01")).thenReturn(Optional.of(staff));
        when(ssoService.isConfigured()).thenReturn(false);

        controller.openNoDuePortal(null, "staff_token", new MockHttpServletRequest(), response);

        assertEquals(503, response.getStatus());
        verify(ssoService, never()).buildHostelSsoParams(anyString());
    }

    @Test
    @DisplayName("Admin token renders an auto-submitting form to the portal")
    void adminTokenRendersAutoSubmittingForm() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("staff_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("staff_token")).thenReturn("warden01");
        StaffEntity staff = new StaffEntity("warden01", "Warden", "hash", "STAFF_ADMIN", null, null, null);
        when(userRepository.findById("warden01")).thenReturn(Optional.of(staff));
        when(ssoService.isConfigured()).thenReturn(true);
        when(ssoService.getPortalUrl()).thenReturn("https://nodue.gces.net.in");
        when(ssoService.buildHostelSsoParams("warden01")).thenReturn(params);

        controller.openNoDuePortal(null, "staff_token", new MockHttpServletRequest(), response);

        assertEquals(200, response.getStatus());
        assertTrue(response.getContentType().startsWith("text/html"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertEquals("no-referrer", response.getHeader("Referrer-Policy"));

        String body = response.getContentAsString();
        assertTrue(body.contains("action=\"https://nodue.gces.net.in/sso/hostel/\""));
        assertTrue(body.contains("name=\"ts\" value=\"1700000000\""));
        assertTrue(body.contains("name=\"nonce\" value=\"abcdefghijklmnopqrstuvwx\""));
        assertTrue(body.contains("name=\"user\" value=\"warden01\""));
        assertTrue(body.contains("name=\"sig\" value=\"deadbeef\""));
        assertTrue(body.contains("document.getElementById(\"sso\").submit()"));
    }

    @Test
    @DisplayName("Availability endpoint reports the configured state")
    void availabilityReportsConfiguredState() {
        when(ssoService.isConfigured()).thenReturn(true);
        Map<String, Boolean> available = controller.availability();
        assertEquals(Boolean.TRUE, available.get("available"));

        when(ssoService.isConfigured()).thenReturn(false);
        Map<String, Boolean> unavailable = controller.availability();
        assertFalse(unavailable.get("available"));
    }
}
