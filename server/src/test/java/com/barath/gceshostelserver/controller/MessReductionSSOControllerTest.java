package com.barath.gceshostelserver.controller;

import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.repository.SessionRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.security.JwtUtils;
import com.barath.gceshostelserver.security.SsoRequestAuthenticator;
import com.barath.gceshostelserver.service.AppSsoParams;
import com.barath.gceshostelserver.service.MessReductionSSOService;
import com.barath.gceshostelserver.service.MessReductionStudentSsoParams;
import com.barath.gceshostelserver.service.SsoTicketService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ContextConfiguration(classes = {MessReductionSSOController.class, SsoRequestAuthenticator.class})
@TestPropertySource(properties = {
        "app.messreduction.url=https://messreduction.gces.net.in"
})
@ExtendWith(SpringExtension.class)
class MessReductionSSOControllerTest {

    @Autowired
    private MessReductionSSOController controller;

    @MockitoBean
    private JwtUtils jwtUtils;

    @MockitoBean
    private MessReductionSSOService ssoService;

    @MockitoBean
    private SsoTicketService ssoTicketService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private SessionRepository sessionRepository;

    @Test
    @DisplayName("Invalid or missing token redirects to staff login with error=unauthorized")
    void missingOrInvalidToken_redirectsUnauthorized() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken(null)).thenReturn(false);

        controller.messReductionSSO(null, null, request, response);

        assertEquals("https://messreduction.gces.net.in/staff-login?error=unauthorized", response.getRedirectedUrl());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Student token returns auto-submitting POST form when SSO is configured")
    void studentToken_returnsAutoSubmitForm() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("student_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("student_token")).thenReturn("22CS001");
        StudentEntity student = new StudentEntity("22CS001", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("22CS001")).thenReturn(Optional.of(student));
        when(ssoService.isStudentSsoConfigured()).thenReturn(true);
        when(ssoService.buildStudentSsoParams("22CS001")).thenReturn(
                new MessReductionStudentSsoParams("1700000000", "nonce_123", "22CS001", "sig_abc")
        );

        controller.messReductionSSO(null, "student_token", request, response);

        assertEquals(200, response.getStatus());
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertEquals("no-referrer", response.getHeader("Referrer-Policy"));
        assertTrue(response.getContentType().startsWith("text/html"));

        String body = response.getContentAsString();
        assertTrue(body.contains("action=\"https://messreduction.gces.net.in/api/auth/hostel-sso\""));
        assertTrue(body.contains("name=\"ts\" value=\"1700000000\""));
        assertTrue(body.contains("name=\"nonce\" value=\"nonce_123\""));
        assertTrue(body.contains("name=\"regno\" value=\"22CS001\""));
        assertTrue(body.contains("name=\"sig\" value=\"sig_abc\""));
        assertTrue(body.contains("document.getElementById(\"sso\").submit()"));
        verify(ssoService, never()).buildStaffSsoParams(anyString());
    }

    @Test
    @DisplayName("Student token redirects to student-login when SSO secret is not configured")
    void studentToken_whenNotConfigured_redirectsSsoNotConfigured() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("student_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("student_token")).thenReturn("22CS001");
        StudentEntity student = new StudentEntity("22CS001", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("22CS001")).thenReturn(Optional.of(student));
        when(ssoService.isStudentSsoConfigured()).thenReturn(false);

        controller.messReductionSSO(null, "student_token", request, response);

        assertEquals("https://messreduction.gces.net.in/student-login?error=sso_not_configured", response.getRedirectedUrl());
        verify(ssoService, never()).buildStudentSsoParams(anyString());
        verify(ssoService, never()).buildStaffSsoParams(anyString());
    }

    @Test
    @DisplayName("Student token with blank regno redirects to student-login with error=unauthorized")
    void studentToken_blankRegno_redirectsUnauthorized() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("student_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("student_token")).thenReturn("   ");
        StudentEntity student = new StudentEntity("   ", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("   ")).thenReturn(Optional.of(student));

        controller.messReductionSSO(null, "student_token", request, response);

        assertEquals("https://messreduction.gces.net.in/student-login?error=unauthorized", response.getRedirectedUrl());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Staff user gets a signed per-person handoff form, never a shared account")
    void validStaffToken_returnsSignedStaffHandoff() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("staff_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("staff_token")).thenReturn("staff_1");
        StaffEntity staff = new StaffEntity("staff_1", "Staff", "hash", "STAFF_WARDEN", null, null, null);
        when(userRepository.findById("staff_1")).thenReturn(Optional.of(staff));
        when(ssoService.isStudentSsoConfigured()).thenReturn(true);
        when(ssoService.buildStaffSsoParams("staff_1")).thenReturn(
                new AppSsoParams("1700000000", "nonce_9", "staff_1", "sig_staff"));

        controller.messReductionSSO(null, "staff_token", request, response);

        assertEquals(200, response.getStatus());
        String body = response.getContentAsString();
        assertTrue(body.contains("action=\"https://messreduction.gces.net.in/api/auth/hostel-staff-sso\""));
        assertTrue(body.contains("name=\"uid\" value=\"staff_1\""));
        assertTrue(body.contains("name=\"sig\" value=\"sig_staff\""));
        assertTrue(response.getHeaders("Set-Cookie").isEmpty(), "no shared-account cookies may be set");
        verify(ssoService, never()).buildStudentSsoParams(anyString());
    }

    @Test
    @DisplayName("One-time ticket resolves the user without a JWT in the URL")
    void ticket_isConsumed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(ssoTicketService.consumeTicket("t1")).thenReturn("staff_2");
        StaffEntity staff = new StaffEntity("staff_2", "Staff", "hash", "STAFF_ADMIN", null, null, null);
        when(userRepository.findById("staff_2")).thenReturn(Optional.of(staff));
        when(ssoService.isStudentSsoConfigured()).thenReturn(true);
        when(ssoService.buildStaffSsoParams("staff_2")).thenReturn(
                new AppSsoParams("1", "n", "staff_2", "s"));

        controller.messReductionSSO("t1", null, request, response);

        assertEquals(200, response.getStatus());
        verify(jwtUtils, never()).validateToken(anyString());
    }
}
