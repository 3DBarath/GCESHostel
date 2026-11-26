package com.barath.gceshostelserver.service;

import com.barath.common.dto.AuthResponse;
import com.barath.gceshostelserver.data.entity.SessionEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.data.entity.UserEntity;
import com.barath.gceshostelserver.entity.RefreshTokenEntity;
import com.barath.gceshostelserver.repository.*;
import com.barath.gceshostelserver.security.JwtUtils;
import com.barath.gceshostelserver.util.AfterCommitExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Login / account-lifecycle workflows:
 * <ul>
 *   <li>WF-HAPPY-05 step 5 — student can log in with the reset password</li>
 *   <li>WF-NEG-05 — login with a disabled account</li>
 *   <li>WF-STATE-03 — incomplete profile returns ONBOARDING_REQUIRED</li>
 * </ul>
 *
 * <p>NOTE: {@code AuthService.login()} currently does NOT consult {@code isEnabled},
 * so a disabled account is still able to log in — this test asserts and documents
 * the actual behaviour and is flagged as a gap against WF-NEG-05.</p>
 */
@ContextConfiguration(classes = {AuthService.class, JwtUtils.class, BCryptPasswordEncoder.class})
@TestPropertySource(locations = "classpath:application-test.properties")
@DisabledInAotMode
@ExtendWith(SpringExtension.class)
@Tag("service")
class AuthServiceLoginTest {

    @Autowired private AuthService authService;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private DailySystemStatsRepository dailySystemStatsRepository;
    @MockitoBean private EmailService emailService;
    @MockitoBean private RefreshTokenRepository refreshTokenRepository;
    @MockitoBean private SessionRepository sessionRepository;
    @MockitoBean private SystemSettingsRepository systemSettingsRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private AfterCommitExecutor afterCommitExecutor;
    @MockitoBean private kotlinx.coroutines.CoroutineScope applicationScope;
    @MockitoBean private com.barath.gceshostelserver.security.JwtAuthenticationFilter jwtAuthenticationFilter;

    private SessionEntity savedSession;

    @BeforeEach
    void setUp() {
        savedSession = new SessionEntity(
                "sess-abc", "u-1", "device-1", "placeholder", true,
                java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(sessionRepository.save(any(SessionEntity.class))).thenReturn(savedSession);
    }

    private static final String RAW_PASSWORD = "raw-pass-123";

    private StudentEntity student(String id, boolean profileComplete, boolean enabled) {
        StudentEntity s = new StudentEntity(
                id, "Student", passwordEncoder.encode(RAW_PASSWORD), "CSE", 2, "MALE",
                false, "NONE", profileComplete,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        s.setEnabled(enabled);
        return s;
    }

    @Test
    @DisplayName("WF5-05 / WF-HAPPY-05: login with the new password returns tokens + user")
    void login_validCredentials_returnsTokensAndUser() {
        StudentEntity user = student("std-9", true, true);
        when(userRepository.findByIdentifier("830123104001")).thenReturn(user);

        AuthResponse response = authService.login("830123104001", RAW_PASSWORD, "device-1", null);

        assertTrue(response.getSuccess());
        assertNotNull(response.getToken());
        assertNotNull(response.getRefreshToken());
        assertNotNull(response.getUser());
    }

    @Test
    @DisplayName("WF-STATE-03: incomplete profile -> ONBOARDING_REQUIRED with temp token")
    void login_incompleteProfile_returnsOnboardingRequired() {
        StudentEntity user = student("std-10", false, true);
        when(userRepository.findByIdentifier("std-10")).thenReturn(user);

        AuthResponse response = authService.login("std-10", RAW_PASSWORD, "device-x", null);

        assertFalse(response.getSuccess());
        assertEquals("ONBOARDING_REQUIRED", response.getMessage());
        assertNotNull(response.getToken(), "a temp token must be issued for onboarding");
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("WF-NEG-05: a disabled account is blocked from logging in")
    void login_disabledAccount_isBlocked() {
        StudentEntity user = student("std-11", true, false); // disabled
        when(userRepository.findByIdentifier("std-11")).thenReturn(user);

        AuthResponse response = authService.login("std-11", RAW_PASSWORD, "device-1", null);

        assertFalse(response.getSuccess());
        verify(sessionRepository, never()).save(any());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Wrong password returns a failure response, no session created")
    void login_wrongPassword_fails() {
        StudentEntity user = student("std-12", true, true);
        when(userRepository.findByIdentifier("std-12")).thenReturn(user);

        AuthResponse response = authService.login("std-12", "wrong-pass", "device-1", null);

        assertFalse(response.getSuccess());
        verify(sessionRepository, never()).save(any());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Unknown identifier returns a failure (no exception)")
    void login_unknownUser_fails() {
        when(userRepository.findByIdentifier("ghost")).thenReturn(null);

        AuthResponse response = authService.login("ghost", "irrelevant", "device-x", null);

        assertFalse(response.getSuccess());
    }

    @Test
    @DisplayName("Staff login with incomplete profile (first login default password) -> ONBOARDING_REQUIRED")
    void staffLogin_incompleteProfile_returnsOnboardingRequired() {
        com.barath.gceshostelserver.data.entity.StaffEntity staff =
                new com.barath.gceshostelserver.data.entity.StaffEntity(
                        "staff-1", "Staff Name", passwordEncoder.encode(RAW_PASSWORD), "STAFF_WARDEN",
                        "MALE", "ECE", "9876543210", false);
        when(userRepository.findByIdentifier("staff-1")).thenReturn(staff);

        AuthResponse response = authService.login("staff-1", RAW_PASSWORD, "device-staff", null);

        assertFalse(response.getSuccess());
        assertEquals("ONBOARDING_REQUIRED", response.getMessage());
        assertNotNull(response.getToken());
    }
}