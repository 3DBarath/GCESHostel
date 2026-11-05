package com.barath.gceshostelserver.controller;

import com.barath.gceshostelserver.security.JwtUtils;
import com.barath.gceshostelserver.service.HostelSsoParams;
import com.barath.gceshostelserver.service.NoDuePortalSSOService;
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

    private final HostelSsoParams params =
            new HostelSsoParams("1700000000", "abcdefghijklmnopqrstuvwx", "warden01", "deadbeef");

    @Test
    @DisplayName("Missing token returns 401 and never builds an SSO link")
    void missingTokenReturnsUnauthorized() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.openNoDuePortal(null, new MockHttpServletRequest(), response);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Invalid token returns 401 and never builds an SSO link")
    void invalidTokenReturnsUnauthorized() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("bad_token")).thenReturn(false);

        controller.openNoDuePortal("bad_token", new MockHttpServletRequest(), response);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Student token returns 403 and never builds an SSO link")
    void studentTokenReturnsForbidden() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("student_token")).thenReturn(true);
        when(jwtUtils.getRoleFromToken("student_token")).thenReturn("STUDENT");

        controller.openNoDuePortal("student_token", new MockHttpServletRequest(), response);

        assertEquals(403, response.getStatus());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Missing secret returns 503 and never builds an SSO link")
    void missingSecretReturnsServiceUnavailable() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("staff_token")).thenReturn(true);
        when(jwtUtils.getRoleFromToken("staff_token")).thenReturn("STAFF_ADMIN");
        when(ssoService.isConfigured()).thenReturn(false);

        controller.openNoDuePortal("staff_token", new MockHttpServletRequest(), response);

        assertEquals(503, response.getStatus());
        verify(ssoService, never()).buildHostelSsoParams(anyString());
    }

    @Test
    @DisplayName("Admin token renders an auto-submitting form to the portal")
    void adminTokenRendersAutoSubmittingForm() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("staff_token")).thenReturn(true);
        when(jwtUtils.getRoleFromToken("staff_token")).thenReturn("STAFF_ADMIN");
        when(jwtUtils.getUserIdFromToken("staff_token")).thenReturn("warden01");
        when(ssoService.isConfigured()).thenReturn(true);
        when(ssoService.getPortalUrl()).thenReturn("https://nodue.gces.net.in");
        when(ssoService.buildHostelSsoParams("warden01")).thenReturn(params);

        controller.openNoDuePortal("staff_token", new MockHttpServletRequest(), response);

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
