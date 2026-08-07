package com.barath.gceshostelserver.service;

import com.barath.common.dto.AuthResponse;
import com.barath.common.dto.RefreshTokenRequest;
import com.barath.common.dto.SystemStatusResponse;
import com.barath.common.dto.VerifyStudentRequest;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.common.exception.ResourceNotFoundException;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.data.entity.SessionEntity;
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity;
import com.barath.gceshostelserver.data.entity.UserEntity;
import com.barath.gceshostelserver.entity.DailySystemStats;
import com.barath.gceshostelserver.entity.RefreshTokenEntity;
import com.barath.gceshostelserver.repository.*;
import com.barath.gceshostelserver.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive test suite for {@link AuthService}.
 *
 * <p>Design decisions:
 * <ul>
 *   <li>Spring context wires {@link AuthService} so @Transactional annotations are respected
 *       at the proxy boundary — without this, @Transactional is invisible to plain unit tests.
 *   <li>{@link JwtUtils} is a real bean loaded from {@code application-test.properties}
 *       (injected secret) rather than a mock — this ensures generateToken() calls
 *       produce valid tokens and getRoleFromToken() actually parses them.
 *   <li>All repositories are @MockitoBean so no database is started.
 *   <li>Helper factories in @BeforeEach build reusable entity stubs to avoid repetition.
 *   <li>The OTP token in forgotPassword() is random — assertions use ArgumentCaptor to
 *       capture and verify the actual value rather than hard-coding it.
 * </ul>
 */
@ContextConfiguration(classes = {AuthService.class, JwtUtils.class, BCryptPasswordEncoder.class})
@TestPropertySource(locations = "classpath:application-test.properties")
@DisabledInAotMode
@ExtendWith(SpringExtension.class)
@Tag("service")
class AuthServiceTest {

    // ── Spring wired SUT ──────────────────────────────────────────────────────
    @Autowired
    private AuthService authService;

    // ── Mocked dependencies ───────────────────────────────────────────────────
    @MockitoBean private DailySystemStatsRepository dailySystemStatsRepository;
    @MockitoBean private EmailService emailService;
    @MockitoBean private RefreshTokenRepository refreshTokenRepository;
    @MockitoBean private SessionRepository sessionRepository;
    @MockitoBean private SystemSettingsRepository systemSettingsRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private com.barath.gceshostelserver.util.AfterCommitExecutor afterCommitExecutor;
    @MockitoBean private kotlinx.coroutines.CoroutineScope applicationScope;

    // The PasswordEncoder bean is a real BCryptPasswordEncoder provided by
    // BCryptPasswordEncoder.class in @ContextConfiguration above.
    @Autowired private PasswordEncoder passwordEncoder;

    // ── Shared state ──────────────────────────────────────────────────────────

    /** A stats object representing today with emailCount=3 (well under 300 limit). */
    private DailySystemStats underLimitStats;

    /** A user entity with a valid future reset-token expiry. */
    private UserEntity userWithValidResetToken;

    @BeforeEach
    void setUp() {
        underLimitStats = new DailySystemStats();
        underLimitStats.setEmailCount(3);

        userWithValidResetToken = buildUserEntity("user-1", "test@gces.edu");
        userWithValidResetToken.setResetPasswordToken("VALID-OTP");
        userWithValidResetToken.setResetPasswordTokenExpiry(LocalDateTime.now().plusMinutes(15));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getSystemStatus()
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getSystemStatus()")
    class GetSystemStatus {

        @Test
        @DisplayName("When settings exist — returns real isAppLocked=true and lockMessage")
        void settingsExist_lockedTrue_returnsCorrectStatus() {
            SystemSettingsEntity settings = buildSettings(true, "Emergency maintenance");
            when(systemSettingsRepository.findById("GLOBAL")).thenReturn(Optional.of(settings));

            SystemStatusResponse response = authService.getSystemStatus();

            assertTrue(response.isAppLocked());
            assertEquals("Emergency maintenance", response.getLockMessage());
            verify(systemSettingsRepository).findById("GLOBAL");
        }

        @Test
        @DisplayName("When settings exist — returns isAppLocked=false")
        void settingsExist_lockedFalse_returnsCorrectStatus() {
            SystemSettingsEntity settings = buildSettings(false, null);
            when(systemSettingsRepository.findById("GLOBAL")).thenReturn(Optional.of(settings));

            SystemStatusResponse response = authService.getSystemStatus();

            assertFalse(response.isAppLocked());
            verify(systemSettingsRepository).findById("GLOBAL");
        }

        @Test
        @DisplayName("When no settings row exists — defaults to not locked (new SystemSettingsEntity())")
        void noSettingsRow_defaultsToUnlocked() {
            when(systemSettingsRepository.findById("GLOBAL")).thenReturn(Optional.empty());

            SystemStatusResponse response = authService.getSystemStatus();

            // SystemSettingsEntity() defaults isAppLocked=false
            assertFalse(response.isAppLocked());
        }

        @Test
        @DisplayName("Repository failure propagates out of service")
        void repositoryThrows_exceptionPropagates() {
            when(systemSettingsRepository.findById(any()))
                    .thenThrow(new RuntimeException("DB down"));

            assertThrows(RuntimeException.class, () -> authService.getSystemStatus());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // refreshToken()
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("refreshToken()")
    class RefreshToken {

        @Test
        @DisplayName("Happy path — returns new access and refresh tokens, revokes old token")
        void validToken_notExpired_notRevoked_activeSession_returnsNewTokens() {
            // Arrange
            String oldRefreshToken = "old-refresh-uuid";
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            user.setRole("STUDENT");

            RefreshTokenEntity rtEntity = buildRefreshToken(oldRefreshToken, "u-1",
                    LocalDateTime.now().plusDays(10), false);
            SessionEntity session = buildSession("u-1", "sess-abc");

            when(refreshTokenRepository.findByToken(oldRefreshToken)).thenReturn(rtEntity);
            when(userRepository.findById("u-1")).thenReturn(Optional.of(user));
            when(sessionRepository.findByUserIdAndIsActive("u-1", true)).thenReturn(List.of(session));
            when(sessionRepository.save(any(SessionEntity.class))).thenReturn(session);
            when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenReturn(rtEntity);

            RefreshTokenRequest request = new RefreshTokenRequest(oldRefreshToken);

            // Act
            AuthResponse response = authService.refreshToken(request);

            // Assert
            assertTrue(response.getSuccess());
            assertEquals("Token refreshed successfully", response.getMessage());
            assertNotNull(response.getToken(), "New access token must not be null");
            assertNotNull(response.getRefreshToken(), "New refresh token must not be null");
            assertNotEquals(oldRefreshToken, response.getRefreshToken(),
                    "New refresh token must differ from old");

            verify(refreshTokenRepository).revokeToken(oldRefreshToken);
            verify(sessionRepository).save(session); // session's accessToken was updated
            verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
        }

        @Test
        @DisplayName("WF-BOUND-05: a refresh token nearing expiry (364d left) still refreshes and rotates a fresh 365d token")
        void nearExpiry_refreshToken_stillWorksAndRotates() {
            String oldRefreshToken = "near-expiry-uuid";
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            user.setRole("STUDENT");

            RefreshTokenEntity nearExpiry = buildRefreshToken(oldRefreshToken, "u-1",
                    LocalDateTime.now().plusDays(364), false);
            SessionEntity session = buildSession("u-1", "sess-abc");

            when(refreshTokenRepository.findByToken(oldRefreshToken)).thenReturn(nearExpiry);
            when(userRepository.findById("u-1")).thenReturn(Optional.of(user));
            when(sessionRepository.findByUserIdAndIsActive("u-1", true)).thenReturn(List.of(session));
            when(sessionRepository.save(any(SessionEntity.class))).thenReturn(session);
            when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenReturn(nearExpiry);

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest(oldRefreshToken));
            assertTrue(response.getSuccess(), "Near-expiry refresh token must still be accepted");
            assertNotNull(response.getRefreshToken());

            ArgumentCaptor<RefreshTokenEntity> captor = ArgumentCaptor.forClass(RefreshTokenEntity.class);
            verify(refreshTokenRepository).save(captor.capture());
            RefreshTokenEntity freshlyIssued = captor.getValue();
            assertTrue(freshlyIssued.getExpiresAt().isAfter(LocalDateTime.now().plusDays(364)),
                    "Rotated refresh token must get a fresh 365-day window");
        }

        @Test
        @DisplayName("Unknown refresh token — returns failure, no side effects")
        void unknownToken_returnsFailureResponse() {
            when(refreshTokenRepository.findByToken(any())).thenReturn(null);

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest("ghost-token"));

            assertFalse(response.getSuccess());
            assertEquals("Invalid refresh token", response.getMessage());
            verifyNoInteractions(sessionRepository, userRepository);
        }

        @Test
        @DisplayName("Expired refresh token — returns failure, does not issue new token")
        void expiredToken_returnsFailureResponse() {
            RefreshTokenEntity expired = buildRefreshToken("exp-token", "u-1",
                    LocalDateTime.now().minusSeconds(1), false); // expired 1s ago
            when(refreshTokenRepository.findByToken("exp-token")).thenReturn(expired);

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest("exp-token"));

            assertFalse(response.getSuccess());
            assertEquals("Refresh token expired", response.getMessage());
            verify(refreshTokenRepository, never()).revokeToken(any());
        }

        @Test
        @DisplayName("Revoked refresh token — returns failure, does not issue new token")
        void revokedToken_returnsFailureResponse() {
            RefreshTokenEntity revoked = buildRefreshToken("rev-token", "u-1",
                    LocalDateTime.now().plusDays(1), true); // isRevoked=true
            when(refreshTokenRepository.findByToken("rev-token")).thenReturn(revoked);

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest("rev-token"));

            assertFalse(response.getSuccess());
            assertEquals("Refresh token has been revoked", response.getMessage());
            verify(refreshTokenRepository, never()).revokeToken(any());
        }

        @Test
        @DisplayName("Revoked refresh token within grace window — accepted and re-issues tokens")
        void revokedWithinGrace_returnsNewTokens() {
            String replayedToken = "replayed-token";
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            user.setRole("STUDENT");

            // Revoked 30 seconds ago — within the 2-minute rotation grace window.
            RefreshTokenEntity rtEntity = new RefreshTokenEntity(
                    0L, replayedToken, "u-1", LocalDateTime.now().plusDays(10),
                    LocalDateTime.now(), true, LocalDateTime.now().minusSeconds(30));
            SessionEntity session = buildSession("u-1", "sess-grace");

            when(refreshTokenRepository.findByToken(replayedToken)).thenReturn(rtEntity);
            when(userRepository.findById("u-1")).thenReturn(Optional.of(user));
            when(sessionRepository.findByUserIdAndIsActive("u-1", true)).thenReturn(List.of(session));
            when(sessionRepository.save(any(SessionEntity.class))).thenReturn(session);
            when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenReturn(rtEntity);

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest(replayedToken));

            assertTrue(response.getSuccess());
            assertEquals("Token refreshed successfully", response.getMessage());
            assertNotNull(response.getToken(), "New access token must not be null");
            assertNotNull(response.getRefreshToken(), "New refresh token must not be null");
            assertNotEquals(replayedToken, response.getRefreshToken(),
                    "New refresh token must differ from the replayed one");
            verify(refreshTokenRepository).revokeToken(replayedToken);
        }

        @Test
        @DisplayName("Valid token but no active sessions — returns session expired failure")
        void validToken_noActiveSessions_returnsSessionExpired() {
            RefreshTokenEntity rt = buildRefreshToken("rt-1", "u-1",
                    LocalDateTime.now().plusDays(1), false);
            when(refreshTokenRepository.findByToken("rt-1")).thenReturn(rt);
            when(userRepository.findById("u-1")).thenReturn(Optional.empty()); // user not found too
            when(sessionRepository.findByUserIdAndIsActive("u-1", true)).thenReturn(List.of());

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest("rt-1"));

            assertFalse(response.getSuccess());
            assertEquals("Session expired or revoked", response.getMessage());
        }

        @Test
        @DisplayName("User not found in DB — role falls back to STUDENT in generated token")
        void userNotFound_roleDefaultsToStudent() {
            RefreshTokenEntity rt = buildRefreshToken("rt-2", "u-unknown",
                    LocalDateTime.now().plusDays(1), false);
            SessionEntity session = buildSession("u-unknown", "sess-xyz");

            when(refreshTokenRepository.findByToken("rt-2")).thenReturn(rt);
            when(userRepository.findById("u-unknown")).thenReturn(Optional.empty());
            when(sessionRepository.findByUserIdAndIsActive("u-unknown", true))
                    .thenReturn(List.of(session));
            when(sessionRepository.save(any())).thenReturn(session);
            when(refreshTokenRepository.save(any())).thenReturn(rt);

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest("rt-2"));

            // Success is still expected — STUDENT is the safe default
            assertTrue(response.getSuccess());
            assertNotNull(response.getToken());
        }

        @Test
        @DisplayName("refreshToken() with null token string — returns failure gracefully")
        void nullTokenString_returnsFailure() {
            when(refreshTokenRepository.findByToken(null)).thenReturn(null);

            AuthResponse response = authService.refreshToken(new RefreshTokenRequest(null));

            assertFalse(response.getSuccess());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // logout()
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("logout()")
    class Logout {

        @Test
        @DisplayName("Happy path — revokes tokens, clears FCM token")
        void userExists_revokesTokensAndClearsFcm() {
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            user.setFcmToken("old-fcm-token");
            when(userRepository.findById("u-1")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);

            authService.logout("u-1");

            verify(refreshTokenRepository).deleteByUserId("u-1");
            // Assert FCM token was cleared on the entity before save
            ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
            verify(userRepository).save(captor.capture());
            assertNull(captor.getValue().getFcmToken(), "FCM token must be nulled on logout");
        }

        @Test
        @DisplayName("User not found — still deletes refresh tokens, does not throw")
        void userNotFound_stillDeletesRefreshTokens() {
            when(userRepository.findById("ghost")).thenReturn(Optional.empty());

            assertDoesNotThrow(() -> authService.logout("ghost"));

            verify(refreshTokenRepository).deleteByUserId("ghost");
            verify(userRepository, never()).save(any()); // no save if user not found
        }

        @Test
        @DisplayName("refreshTokenRepository.deleteByUserId() throws — exception propagates")
        void deleteTokensThrows_exceptionPropagates() {
            doThrow(new RuntimeException("DB error"))
                    .when(refreshTokenRepository).deleteByUserId("u-1");

            assertThrows(RuntimeException.class, () -> authService.logout("u-1"));
            verify(userRepository, never()).findById(any()); // should not even reach user lookup
        }

        @Test
        @DisplayName("userRepository.save() throws — exception propagates (FCM clear side effect)")
        void saveFcmThrows_exceptionPropagates() {
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            when(userRepository.findById("u-1")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenThrow(new RuntimeException("save failed"));

            assertThrows(RuntimeException.class, () -> authService.logout("u-1"));
            verify(refreshTokenRepository).deleteByUserId("u-1");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // forgotPassword()
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("forgotPassword()")
    class ForgotPassword {

        @Test
        @DisplayName("Happy path APP platform — sends email with 'GCES Hostel App' service name")
        void validUser_appPlatform_sendsCorrectEmail() {
            UserEntity user = buildUserEntity("u-1", "student@gces.edu");
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(underLimitStats));
            when(userRepository.findByEmail("student@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(underLimitStats);
            doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

            authService.forgotPassword("student@gces.edu", "APP");

            ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
            verify(emailService).sendEmail(eq("student@gces.edu"), eq("Password Reset Request"), bodyCaptor.capture());
            assertTrue(bodyCaptor.getValue().contains("GCES Hostel App"),
                    "Email body must reference 'GCES Hostel App' for APP platform");
        }

        @Test
        @DisplayName("Happy path WEB platform — sends email with 'GCES Hostel Staff Portal' service name")
        void validUser_webPlatform_sendsCorrectEmail() {
            UserEntity user = buildUserEntity("u-1", "staff@gces.edu");
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(underLimitStats));
            when(userRepository.findByEmail("staff@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(underLimitStats);
            doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

            authService.forgotPassword("staff@gces.edu", "WEB");

            ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
            verify(emailService).sendEmail(eq("staff@gces.edu"), eq("Password Reset Request"), bodyCaptor.capture());
            assertTrue(bodyCaptor.getValue().contains("GCES Hostel Staff Portal"),
                    "Email body must reference 'GCES Hostel Staff Portal' for WEB platform");
        }

        @Test
        @DisplayName("OTP is a 6-character alphanumeric string saved on the user entity")
        void otpIsSixDigits_savedOnUser() {
            UserEntity user = buildUserEntity("u-1", "student@gces.edu");
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(underLimitStats));
            when(userRepository.findByEmail("student@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(underLimitStats);
            doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

            authService.forgotPassword("student@gces.edu", "APP");

            // Capture the entity that was saved to check OTP was set correctly
            ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
            verify(userRepository).save(userCaptor.capture());
            String otp = userCaptor.getValue().getResetPasswordToken();
            assertNotNull(otp, "OTP must be set on user");
            assertTrue(otp.matches("[A-Za-z0-9]{6}"), "OTP must be exactly 6 alphanumeric characters, got: " + otp);
        }

        @Test
        @DisplayName("OTP expiry is set ~20 minutes in the future")
        void otpExpiry_isApproximately20MinutesFromNow() {
            UserEntity user = buildUserEntity("u-1", "student@gces.edu");
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(underLimitStats));
            when(userRepository.findByEmail("student@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(underLimitStats);
            doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

            LocalDateTime before = LocalDateTime.now().plusMinutes(19);
            authService.forgotPassword("student@gces.edu", "APP");
            LocalDateTime after = LocalDateTime.now().plusMinutes(21);

            ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
            verify(userRepository).save(captor.capture());
            LocalDateTime expiry = captor.getValue().getResetPasswordTokenExpiry();
            assertNotNull(expiry);
            assertTrue(!expiry.isBefore(before) && !expiry.isAfter(after),
                    "Expiry should be ~20 min in future, was: " + expiry);
        }

        @Test
        @DisplayName("Email count is incremented and saved")
        void emailCountIncremented() {
            underLimitStats.setEmailCount(5);
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(underLimitStats));
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            when(userRepository.findByEmail("s@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(underLimitStats);
            doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

            authService.forgotPassword("s@gces.edu", "WEB");

            ArgumentCaptor<DailySystemStats> statsCaptor = ArgumentCaptor.forClass(DailySystemStats.class);
            verify(dailySystemStatsRepository).save(statsCaptor.capture());
            assertEquals(6, statsCaptor.getValue().getEmailCount(),
                    "Email count should be incremented from 5 to 6");
        }

        @Test
        @DisplayName("Daily limit reached (count=300) — throws ValidationException, no email sent")
        void dailyLimitReached_throwsValidationException() {
            DailySystemStats atLimit = new DailySystemStats();
            atLimit.setEmailCount(300);
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(atLimit));

            assertThrows(ValidationException.class,
                    () -> authService.forgotPassword("any@gces.edu", "WEB"));

            verifyNoInteractions(emailService);
            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("Email count 299 (one below limit) — proceeds normally, not blocked")
        void atLimitMinus1_proceedsNormally() {
            DailySystemStats highStats = new DailySystemStats();
            highStats.setEmailCount(299); // still under 300
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(highStats));
            when(userRepository.findByEmail("s@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(highStats);
            doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

            assertDoesNotThrow(() -> authService.forgotPassword("s@gces.edu", "WEB"));
        }

        @Test
        @DisplayName("No stats row today — creates new with emailCount=0, proceeds")
        void noStatsRow_createsNewAndProceeds() {
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.empty()); // no row today
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            when(userRepository.findByEmail("s@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(new DailySystemStats());
            doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

            assertDoesNotThrow(() -> authService.forgotPassword("s@gces.edu", "WEB"));
        }

        @Test
        @DisplayName("User not found by email — throws ResourceNotFoundException, no email sent")
        void userNotFound_throwsResourceNotFoundException() {
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(underLimitStats));
            when(userRepository.findByEmail("ghost@gces.edu")).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> authService.forgotPassword("ghost@gces.edu", "WEB"));

            verifyNoInteractions(emailService);
        }

        @Test
        @DisplayName("emailService.sendEmail() throws — exception propagates after userRepository.save()")
        void emailServiceThrows_exceptionPropagates() {
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                    .thenReturn(Optional.of(underLimitStats));
            when(userRepository.findByEmail("s@gces.edu")).thenReturn(Optional.of(user));
            when(userRepository.save(any())).thenReturn(user);
            when(dailySystemStatsRepository.save(any())).thenReturn(underLimitStats);
            doThrow(new RuntimeException("SMTP failure"))
                    .when(emailService).sendEmail(anyString(), anyString(), anyString());

            assertThrows(RuntimeException.class,
                    () -> authService.forgotPassword("s@gces.edu", "WEB"));

            // User and stats were already saved before email was called — this is
            // a known connection-leak risk area; verify the saves happened
            verify(userRepository).save(any());
            verify(dailySystemStatsRepository).save(any());
        }

        @Test
        @DisplayName("Platform casing is case-insensitive (app vs APP vs App)")
        void platformCaseInsensitive_appInAnyCase_usesAppServiceName() {
            for (String variant : new String[]{"app", "APP", "App", "aPp"}) {
                reset(emailService, userRepository, dailySystemStatsRepository);
                UserEntity user = buildUserEntity("u-1", "s@gces.edu");
                when(dailySystemStatsRepository.findById(any(LocalDate.class)))
                        .thenReturn(Optional.of(underLimitStats));
                when(userRepository.findByEmail("s@gces.edu")).thenReturn(Optional.of(user));
                when(userRepository.save(any())).thenReturn(user);
                when(dailySystemStatsRepository.save(any())).thenReturn(underLimitStats);
                doNothing().when(emailService).sendEmail(anyString(), anyString(), anyString());

                authService.forgotPassword("s@gces.edu", variant);

                ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
                verify(emailService).sendEmail(anyString(), anyString(), bodyCaptor.capture());
                assertTrue(bodyCaptor.getValue().contains("GCES Hostel App"),
                        "Platform '" + variant + "' should resolve to 'GCES Hostel App'");
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // resetPassword()
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("resetPassword()")
    class ResetPassword {

        @Test
        @DisplayName("Happy path — password is BCrypt-hashed, token fields cleared, user saved")
        void validToken_notExpired_resetsPasswordAndClearsToken() {
            when(userRepository.findByResetPasswordToken("VALID-OTP"))
                    .thenReturn(Optional.of(userWithValidResetToken));
            when(userRepository.save(any())).thenReturn(userWithValidResetToken);

            authService.resetPassword("VALID-OTP", "NewPassword123!");

            ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
            verify(userRepository).save(captor.capture());
            UserEntity saved = captor.getValue();

            // Password must be encoded, not stored in plain text
            assertTrue(passwordEncoder.matches("NewPassword123!", saved.getPassword()),
                    "Stored password must be BCrypt hash of new password");
            assertNull(saved.getResetPasswordToken(), "Reset token must be cleared after use");
            assertNull(saved.getResetPasswordTokenExpiry(), "Reset token expiry must be cleared after use");
        }

        @Test
        @DisplayName("Invalid token — throws PermissionDeniedException")
        void invalidToken_throwsPermissionDeniedException() {
            when(userRepository.findByResetPasswordToken("INVALID")).thenReturn(Optional.empty());

            PermissionDeniedException ex = assertThrows(PermissionDeniedException.class,
                    () -> authService.resetPassword("INVALID", "newpass"));

            assertTrue(ex.getMessage().contains("Invalid password reset token"));
            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("Expired token — throws PermissionDeniedException, password not changed")
        void expiredToken_throwsPermissionDeniedException() {
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            user.setResetPasswordToken("EXPIRED-OTP");
            user.setResetPasswordTokenExpiry(LocalDateTime.now().minusMinutes(1)); // expired

            when(userRepository.findByResetPasswordToken("EXPIRED-OTP"))
                    .thenReturn(Optional.of(user));

            PermissionDeniedException ex = assertThrows(PermissionDeniedException.class,
                    () -> authService.resetPassword("EXPIRED-OTP", "newpass"));

            assertTrue(ex.getMessage().contains("expired"));
            verify(userRepository, never()).save(any());
        }

        @Test
        @DisplayName("Token expiry is exactly now (boundary) — treated as expired")
        void tokenExpiryExactlyNow_treatedAsExpired() {
            UserEntity user = buildUserEntity("u-1", "s@gces.edu");
            user.setResetPasswordToken("BOUNDARY-OTP");
            // Set expiry to just before now — isBefore(now) == true
            user.setResetPasswordTokenExpiry(LocalDateTime.now().minusNanos(1));

            when(userRepository.findByResetPasswordToken("BOUNDARY-OTP"))
                    .thenReturn(Optional.of(user));

            assertThrows(PermissionDeniedException.class,
                    () -> authService.resetPassword("BOUNDARY-OTP", "newpass"));
        }

        @Test
        @DisplayName("Empty new password — still encodes and saves (validation is caller's job)")
        void emptyPassword_encodedAndSaved() {
            when(userRepository.findByResetPasswordToken("VALID-OTP"))
                    .thenReturn(Optional.of(userWithValidResetToken));
            when(userRepository.save(any())).thenReturn(userWithValidResetToken);

            // AuthService itself does no password strength validation
            assertDoesNotThrow(() -> authService.resetPassword("VALID-OTP", ""));

            verify(userRepository).save(any());
        }

        @Test
        @DisplayName("userRepository.findByResetPasswordToken() throws — propagates")
        void repositoryThrows_propagates() {
            when(userRepository.findByResetPasswordToken(any()))
                    .thenThrow(new RuntimeException("DB error"));

            assertThrows(RuntimeException.class,
                    () -> authService.resetPassword("any-token", "pass"));
        }

        @Test
        @DisplayName("WF-BOUND-03 (GAP): a 5-char weak password is accepted — no min-length check in the service")
        void weakShortPassword_accepted() {
            when(userRepository.findByResetPasswordToken("VALID-OTP"))
                    .thenReturn(Optional.of(userWithValidResetToken));
            when(userRepository.save(any())).thenReturn(userWithValidResetToken);

            // Requested rule: reject < 6 chars. Actual: ResetPasswordRequest is unconstrained
            // and AuthService does no length/complexity check, so "12345" passes.
            assertDoesNotThrow(() -> authService.resetPassword("VALID-OTP", "12345"));

            ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
            verify(userRepository).save(captor.capture());
            assertTrue(passwordEncoder.matches("12345", captor.getValue().getPassword()));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // verifyStudentDetails()
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("verifyStudentDetails()")
    class VerifyStudentDetails {

        @Test
        @DisplayName("Valid registerNo and correct password — returns true")
        void validRegisterNo_correctPassword_returnsTrue() {
            UserEntity user = buildUserEntity("830123104001", "student@gces.edu");
            when(userRepository.findByIdentifier("830123104001")).thenReturn(user);

            VerifyStudentRequest request = new VerifyStudentRequest("830123104001", "default-password");
            boolean result = authService.verifyStudentDetails(request);

            assertTrue(result, "Should return true for valid registerNo and correct password");
        }

        @Test
        @DisplayName("Valid registerNo but incorrect password — returns false")
        void validRegisterNo_incorrectPassword_returnsFalse() {
            UserEntity user = buildUserEntity("830123104001", "student@gces.edu");
            when(userRepository.findByIdentifier("830123104001")).thenReturn(user);

            VerifyStudentRequest request = new VerifyStudentRequest("830123104001", "wrong-password");
            boolean result = authService.verifyStudentDetails(request);

            assertFalse(result, "Should return false for wrong password");
        }

        @Test
        @DisplayName("Unknown identifier — returns false")
        void unknownIdentifier_returnsFalse() {
            when(userRepository.findByIdentifier("unknown-id")).thenReturn(null);

            VerifyStudentRequest request = new VerifyStudentRequest("unknown-id", "password");
            boolean result = authService.verifyStudentDetails(request);

            assertFalse(result, "Should return false if user not found");
        }

        @Test
        @DisplayName("User has null password — returns false")
        void nullUserPassword_returnsFalse() {
            UserEntity user = buildUserEntity("830123104001", "student@gces.edu");
            user.setPassword(null);
            when(userRepository.findByIdentifier("830123104001")).thenReturn(user);

            VerifyStudentRequest request = new VerifyStudentRequest("830123104001", "password");
            boolean result = authService.verifyStudentDetails(request);

            assertFalse(result, "Should return false if user password is null");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Factory helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Builds a minimal {@link UserEntity} stub using {@link com.barath.gceshostelserver.data.entity.StaffEntity},
     * the concrete non-abstract subclass. StaffEntity's primary constructor is
     * {@code (id, name, password, role, gender?, department?, phoneNumber?)}.
     */
    private UserEntity buildUserEntity(String id, String email) {
        com.barath.gceshostelserver.data.entity.StaffEntity entity =
                new com.barath.gceshostelserver.data.entity.StaffEntity(
                        id,                              // student identifier (UUID)
                        "Test User",                     // name
                        passwordEncoder.encode("default-password"), // password
                        "STUDENT",                       // role
                        null,                            // gender (nullable)
                        null,                            // department (nullable)
                        null                             // phoneNumber (nullable)
                );
        entity.setEmail(email);
        return entity;
    }

    private RefreshTokenEntity buildRefreshToken(String token, String userId,
                                                  LocalDateTime expiresAt, boolean revoked) {
        return new RefreshTokenEntity(0L, token, userId, expiresAt, LocalDateTime.now(), revoked, null);
    }

    /**
     * Builds a {@link SessionEntity}. SessionEntity's primary Kotlin constructor has
     * all fields with defaults so the no-arg Java constructor works, then we set fields.
     */
    private SessionEntity buildSession(String userId, String sessionId) {
        SessionEntity s = new SessionEntity(
                sessionId,           // sessionId
                userId,              // userId
                "device-test",       // deviceId
                "placeholder-token", // accessToken
                true,                // isActive
                LocalDateTime.now(), // loginTime
                LocalDateTime.now()  // lastActivity
        );
        return s;
    }

    private SystemSettingsEntity buildSettings(boolean locked, String lockMessage) {
        SystemSettingsEntity s = new SystemSettingsEntity();
        s.setAppLocked(locked);
        s.setAppLockMessage(lockMessage);
        return s;
    }
}
