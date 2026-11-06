package com.barath.gceshostelserver.service;

import com.barath.common.dto.OnboardingRequest;
import com.barath.common.dto.OnboardingResponse;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.data.entity.SessionEntity;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.entity.RefreshTokenEntity;
import com.barath.gceshostelserver.repository.RefreshTokenRepository;
import com.barath.gceshostelserver.repository.SessionRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private SessionRepository sessionRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtUtils jwtUtils;

    private OnboardingService onboardingService;

    @BeforeEach
    void setUp() {
        onboardingService = new OnboardingService(
                userRepository,
                sessionRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtUtils
        );
    }

    @Test
    @DisplayName("Complete onboarding for staff updates password and completes profile")
    void completeOnboarding_staff_success() {
        String tempToken = "temp-token-staff";
        StaffEntity staff = new StaffEntity(
                "staff-101", "Staff John", "old-pass-hash", "STAFF_WARDEN",
                "MALE", "ECE", "9876543210", false
        );

        when(jwtUtils.validateToken(tempToken)).thenReturn(true);
        when(jwtUtils.isTempToken(tempToken)).thenReturn(true);
        when(jwtUtils.getUserIdFromToken(tempToken)).thenReturn("staff-101");
        when(userRepository.findById("staff-101")).thenReturn(Optional.of(staff));
        when(passwordEncoder.encode("newPassword123")).thenReturn("new-pass-hash");

        SessionEntity mockSession = new SessionEntity("sess-100", "staff-101", "onboarding_device", "", true, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(sessionRepository.save(any(SessionEntity.class))).thenReturn(mockSession);
        when(jwtUtils.generateToken(anyString(), anyString(), anyString())).thenReturn("access-token-123");

        OnboardingRequest request = new OnboardingRequest(
                "Staff John", "MALE", "staff@gcek.ac.in", "newPassword123", "newPassword123"
        );

        OnboardingResponse response = onboardingService.completeOnboarding(tempToken, request);

        assertTrue(response.getSuccess());
        assertEquals("new-pass-hash", staff.getPassword());
        assertTrue(staff.isProfileComplete());
        verify(userRepository).save(staff);
        verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
    }

    @Test
    @DisplayName("Complete onboarding for staff with blank optional details preserves existing details and succeeds")
    void completeOnboarding_staff_blankDetails_success() {
        String tempToken = "temp-token-staff-blank";
        StaffEntity staff = new StaffEntity(
                "staff-103", "Staff Original", "old-pass-hash", "STAFF_MESS",
                "FEMALE", "MECH", "9876543212", false
        );

        when(jwtUtils.validateToken(tempToken)).thenReturn(true);
        when(jwtUtils.isTempToken(tempToken)).thenReturn(true);
        when(jwtUtils.getUserIdFromToken(tempToken)).thenReturn("staff-103");
        when(userRepository.findById("staff-103")).thenReturn(Optional.of(staff));
        when(passwordEncoder.encode("newPassword123")).thenReturn("new-pass-hash");

        SessionEntity mockSession = new SessionEntity("sess-101", "staff-103", "onboarding_device", "", true, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(sessionRepository.save(any(SessionEntity.class))).thenReturn(mockSession);
        when(jwtUtils.generateToken(anyString(), anyString(), anyString())).thenReturn("access-token-123");

        OnboardingRequest request = new OnboardingRequest(
                "", "", "", "newPassword123", "newPassword123"
        );

        OnboardingResponse response = onboardingService.completeOnboarding(tempToken, request);

        assertTrue(response.getSuccess());
        assertEquals("new-pass-hash", staff.getPassword());
        assertEquals("Staff Original", staff.getName());
        assertEquals("FEMALE", staff.getGender());
        assertTrue(staff.isProfileComplete());
        verify(userRepository).save(staff);
    }

    @Test
    @DisplayName("Onboarding throws exception if passwords do not match")
    void completeOnboarding_mismatchedPasswords_throwsException() {
        String tempToken = "temp-token";
        StaffEntity staff = new StaffEntity(
                "staff-102", "Staff Jane", "old-hash", "STAFF_ADMIN",
                "FEMALE", "CSE", "9876543211", false
        );

        when(jwtUtils.validateToken(tempToken)).thenReturn(true);
        when(jwtUtils.isTempToken(tempToken)).thenReturn(true);
        when(jwtUtils.getUserIdFromToken(tempToken)).thenReturn("staff-102");
        when(userRepository.findById("staff-102")).thenReturn(Optional.of(staff));

        OnboardingRequest request = new OnboardingRequest(
                "Staff Jane", "FEMALE", "jane@gcek.ac.in", "password123", "differentPassword"
        );

        assertThrows(ValidationException.class, () -> onboardingService.completeOnboarding(tempToken, request));
    }
}
