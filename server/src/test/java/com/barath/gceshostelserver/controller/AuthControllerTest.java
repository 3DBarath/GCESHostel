package com.barath.gceshostelserver.controller;

import com.barath.common.dto.AuthResponse;
import com.barath.common.dto.RefreshTokenRequest;
import com.barath.common.dto.VerifyStudentRequest;
import com.barath.gceshostelserver.dto.ForgotPasswordRequest;
import com.barath.gceshostelserver.dto.ResetPasswordRequest;
import com.barath.gceshostelserver.service.AuthService;
import com.barath.gceshostelserver.service.SsoTicketService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Auth controller workflows:
 * <ul>
 *   <li>WF-HAPPY-05 — forgot password + reset password</li>
 *   <li>WF-NEG-03 — reset with an invalid token surfaces an error (no login transition)</li>
 *   <li>WF-ALT-03 — refresh token rotation (200 on success / 401 on failure)</li>
 * </ul>
 */
@ContextConfiguration(classes = {AuthController.class})
@TestPropertySource(properties = "app.verification-api-key=test-verification-key")
@ExtendWith(SpringExtension.class)
@Tag("controller")
class AuthControllerTest {

    @Autowired
    private AuthController authController;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private SsoTicketService ssoTicketService;

    // ─────────────────────────────────────────────
    // WF-HAPPY-05 — forgot password
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-05: forgot-password delegates to service and returns success")
    void forgotPassword_delegatesAndSucceeds() {
        doNothing().when(authService).forgotPassword("student@gces.edu", "APP");

        ResponseEntity<AuthResponse> response =
                authController.forgotPassword(new ForgotPasswordRequest("student@gces.edu", "APP"));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        verify(authService).forgotPassword("student@gces.edu", "APP");
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-05 — reset password
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-05: reset-password delegates with token+password")
    void resetPassword_delegates() {
        doNothing().when(authService).resetPassword("OTP123", "newPass123");

        ResponseEntity<AuthResponse> response =
                authController.resetPassword(new ResetPasswordRequest("OTP123", "newPass123"));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        verify(authService).resetPassword("OTP123", "newPass123");
    }

    // ─────────────────────────────────────────────
    // WF-NEG-03 — invalid/expired reset token
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-NEG-03: invalid reset token propagates as an error (never a success)")
    void resetPassword_invalidToken_fails() {
        // AuthService throws PermissionDeniedException for invalid tokens; the
        // exception is mapped to 403 by the GlobalExceptionHandler at the MVC layer.
        // Here we verify the controller does NOT swallow it into a fake success.
        doThrow(new com.barath.common.exception.PermissionDeniedException("Invalid password reset token"))
                .when(authService).resetPassword("BAD999", "newPass123");

        assertThrows(com.barath.common.exception.PermissionDeniedException.class,
                () -> authController.resetPassword(new ResetPasswordRequest("BAD999", "newPass123")));
    }

    // ─────────────────────────────────────────────
    // WF-ALT-03 — refresh token rotation
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-ALT-03: successful refresh returns 200 with new tokens")
    void refresh_success_returns200() {
        AuthResponse ok = new AuthResponse(true, "Token refreshed successfully", null,
                "new-access", "new-refresh", null);
        when(authService.refreshToken(any(RefreshTokenRequest.class))).thenReturn(ok);

        ResponseEntity<AuthResponse> response =
                authController.refreshToken(new RefreshTokenRequest("old-refresh"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().getSuccess());
        assertNotNull(response.getBody().getRefreshToken());
        assertNotNull(response.getBody().getToken());
    }

    @Test
    @DisplayName("WF-ALT-03: failed refresh (expired) returns 401, no tokens issued")
    void refresh_failure_returns401() {
        AuthResponse failed = new AuthResponse(false, "Refresh token expired", null, null, null, null);
        when(authService.refreshToken(any(RefreshTokenRequest.class))).thenReturn(failed);

        ResponseEntity<AuthResponse> response =
                authController.refreshToken(new RefreshTokenRequest("expired-refresh"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertFalse(response.getBody().getSuccess());
    }

    // ─────────────────────────────────────────────
    // verify-details (API-key protected)
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("verify-details rejects requests without the correct API key (401)")
    void verifyDetails_wrongApiKey_returns401False() {
        ResponseEntity<Boolean> response =
                authController.verifyDetails("wrong-key", new VerifyStudentRequest("830123104001", "pw"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(false, response.getBody());
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("verify-details accepts requests with the correct API key")
    void verifyDetails_correctApiKey_delegates() {
        when(authService.verifyStudentDetails(any(VerifyStudentRequest.class))).thenReturn(true);

        ResponseEntity<Boolean> response = authController.verifyDetails(
                "test-verification-key", new VerifyStudentRequest("830123104001", "pw"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(true, response.getBody());
        verify(authService).verifyStudentDetails(any(VerifyStudentRequest.class));
    }
}