package com.barath.gceshostelserver.controller;

import com.barath.gceshostelserver.repository.SessionRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.security.JwtUtils;
import com.barath.gceshostelserver.security.SsoRequestAuthenticator;
import com.barath.gceshostelserver.service.MessReductionSSOService;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ContextConfiguration(classes = {MessReductionSSOController.class, SsoRequestAuthenticator.class})
@TestPropertySource(properties = {
        "app.messreduction.url=https://messreduction.gces.net.in",
        "app.messreduction.allow-query-token=false"
})
@ExtendWith(SpringExtension.class)
class MessReductionSSOQueryTokenOffTest {

    @Autowired
    private MessReductionSSOController controller;

    @MockitoBean private JwtUtils jwtUtils;
    @MockitoBean private MessReductionSSOService ssoService;
    @MockitoBean private SsoTicketService ssoTicketService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private SessionRepository sessionRepository;

    @Test
    @DisplayName("With the old link switched off, a valid ?token= is refused")
    void queryTokenRefusedWhenSwitchedOff() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.validateToken("student_token")).thenReturn(true);
        when(jwtUtils.getUserIdFromToken("student_token")).thenReturn("22CS001");

        controller.messReductionSSO(null, "student_token", request, response);

        assertEquals("https://messreduction.gces.net.in/staff-login?error=unauthorized", response.getRedirectedUrl());
        verify(jwtUtils, never()).getUserIdFromToken(anyString());
        verifyNoInteractions(ssoService, userRepository);
    }
}
