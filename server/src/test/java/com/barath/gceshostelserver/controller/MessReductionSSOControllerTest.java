package com.barath.gceshostelserver.controller;

import com.barath.gceshostelserver.security.JwtUtils;
import com.barath.gceshostelserver.service.MessReductionAuthResult;
import com.barath.gceshostelserver.service.MessReductionSSOService;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ContextConfiguration(classes = {MessReductionSSOController.class})
@TestPropertySource(properties = {
        "app.messreduction.url=https://messreduction.gces.net.in",
        "app.messreduction.cookie-domain=.gces.net.in"
})
@ExtendWith(SpringExtension.class)
class MessReductionSSOControllerTest {

    @Autowired
    private MessReductionSSOController controller;

    @MockitoBean
    private JwtUtils jwtUtils;

    @MockitoBean
    private MessReductionSSOService ssoService;

    @Test
    @DisplayName("Invalid or missing token redirects to staff login with error=unauthorized")
    void missingOrInvalidToken_redirectsUnauthorized() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken(null)).thenReturn(false);

        controller.messReductionSSO(null, request, response);

        assertEquals("https://messreduction.gces.net.in/staff-login?error=unauthorized", response.getRedirectedUrl());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Student token redirects to staff login with error=forbidden")
    void studentToken_redirectsForbidden() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("student_token")).thenReturn(true);
        when(jwtUtils.getRoleFromToken("student_token")).thenReturn("STUDENT");

        controller.messReductionSSO("student_token", request, response);

        assertEquals("https://messreduction.gces.net.in/staff-login?error=forbidden", response.getRedirectedUrl());
        verifyNoInteractions(ssoService);
    }

    @Test
    @DisplayName("Valid staff token sets parent domain cookies and redirects to /office")
    void validStaffToken_setsCookiesAndRedirectsOffice() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.validateToken("staff_token")).thenReturn(true);
        when(jwtUtils.getRoleFromToken("staff_token")).thenReturn("STAFF_ADMIN");

        when(ssoService.authenticateStaff()).thenReturn(new MessReductionAuthResult(
                true,
                "mr_jwt_xyz",
                "office",
                "Office",
                null
        ));

        controller.messReductionSSO("staff_token", request, response);

        assertEquals("https://messreduction.gces.net.in/office", response.getRedirectedUrl());

        List<String> cookies = response.getHeaders("Set-Cookie");
        assertNotNull(cookies);
        assertFalse(cookies.isEmpty());

        // Verify staffToken cookie
        assertTrue(cookies.stream().anyMatch(c -> c.contains("staffToken=mr_jwt_xyz") && c.contains("Domain=.gces.net.in")));
        // Verify staffRole cookie
        assertTrue(cookies.stream().anyMatch(c -> c.contains("staffRole=Office") && c.contains("Domain=.gces.net.in")));
        // Verify staffUsername cookie
        assertTrue(cookies.stream().anyMatch(c -> c.contains("staffUsername=office") && c.contains("Domain=.gces.net.in")));
    }
}
