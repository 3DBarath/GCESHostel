package com.barath.gceshostelserver.controller;

import com.barath.common.dto.AuthResponse;
import com.barath.common.dto.LoginRequest;
import com.barath.gceshostelserver.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Login endpoints:
 * <ul>
 *   <li>WF-HAPPY-05 step 5 — login with the reset password succeeds</li>
 *   <li>WF-STATE-03 — login surfaces onboardingRequired to the client</li>
 * </ul>
 */
@ContextConfiguration(classes = {LoginController.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class LoginControllerTest {

    @Autowired
    private LoginController loginController;

    @MockitoBean
    private AuthService authService;

    @Test
    @DisplayName("WF5-HAPPY-05: login returns the service response unchanged (success)")
    void login_success_proxiesResponse() {
        AuthResponse success = new AuthResponse(true, null, null, "token", "refresh", null);
        when(authService.login(anyString(), anyString(), any(), any())).thenReturn(success);

        ResponseEntity<AuthResponse> response = loginController.login(
                new LoginRequest("830123104001", "newpw", "fcm", "dev-1"));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals("token", response.getBody().getToken());
        verify(authService).login("830123104001", "newpw", "dev-1", "fcm");
    }

    @Test
    @DisplayName("WF-STATE-03: login with registration + default password reaches onboarding")
    void login_defaultPassword_onboarding() {
        AuthResponse onboarding = new AuthResponse(false, "ONBOARDING_REQUIRED", null, "temp", null, null);
        when(authService.login(anyString(), anyString(), any(), any())).thenReturn(onboarding);

        ResponseEntity<AuthResponse> response =
                loginController.login(new LoginRequest("830123104001", "830123104001", null, "dev-1"));

        assertEquals(200, response.getStatusCode().value());
        assertEquals("ONBOARDING_REQUIRED", response.getBody().getMessage());
    }
}