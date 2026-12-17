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
                "Staff John", "MALE", "staff@gcek.ac.in", "newPassword123", "newPassword123", "098765 00000"
        );

        OnboardingResponse response = onboardingService.completeOnboarding(tempToken, request);

        assertTrue(response.getSuccess());
        assertEquals("new-pass-hash", staff.getPassword());
        assertTrue(staff.isProfileComplete());
        assertEquals("9876500000", staff.getPhoneNumber());
        verify(userRepository).save(staff);
        verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
    }

    private StaffEntity newStaffFromOffice(String id, String token) {
        // As the hostel office adds staff: no name yet, gender and role set by the office.
        StaffEntity staff = new StaffEntity(id, "", "old-hash", "STAFF_WARDEN", "MALE", null, null, false);
        when(jwtUtils.validateToken(token)).thenReturn(true);
        when(jwtUtils.isTempToken(token)).thenReturn(true);
        when(jwtUtils.getUserIdFromToken(token)).thenReturn(id);
        when(userRepository.findById(id)).thenReturn(Optional.of(staff));
        return staff;
    }

    @Test
    @DisplayName("Staff set their own name, email and phone; the gender the office set is kept")
    void completeOnboarding_staff_keepsOfficeGender() {
        StaffEntity staff = newStaffFromOffice("DW09", "t-dw09");
        when(passwordEncoder.encode("newPassword123")).thenReturn("new-pass-hash");
        when(sessionRepository.save(any(SessionEntity.class))).thenReturn(
                new SessionEntity("sess-9", "DW09", "onboarding_device", "", true, java.time.LocalDateTime.now(), java.time.LocalDateTime.now()));
        when(jwtUtils.generateToken(anyString(), anyString(), anyString())).thenReturn("access");

        onboardingService.completeOnboarding("t-dw09", new OnboardingRequest(
                " Test Deputy S ", "FEMALE", "dw09@gcek.ac.in", "newPassword123", "newPassword123", "9876500009"));

        assertEquals("Test Deputy S", staff.getName());
        assertEquals("MALE", staff.getGender());
        assertEquals("dw09@gcek.ac.in", staff.getEmail());
        assertEquals("9876500009", staff.getPhoneNumber());
        assertTrue(staff.isProfileComplete());
    }

    @Test
    @DisplayName("Staff first-time setup without a mobile number is refused")
    void completeOnboarding_staff_withoutPhone_isRefused() {
        StaffEntity staff = newStaffFromOffice("DW10", "t-dw10");
        ValidationException e = assertThrows(ValidationException.class, () -> onboardingService.completeOnboarding("t-dw10",
                new OnboardingRequest("Test Deputy", "", "dw10@gcek.ac.in", "newPassword123", "newPassword123", null)));
        assertTrue(e.getMessage().contains("mobile"));
        assertFalse(staff.isProfileComplete());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("The setup form asks students for a gender but not staff")
    void form_staffAndStudent() {
        newStaffFromOffice("DW11", "t-dw11");
        com.barath.common.dto.OnboardingForm staffForm = onboardingService.form("t-dw11");
        assertEquals("STAFF", staffForm.getKind());
        assertFalse(staffForm.getAskGender());

        StudentEntity student = newStudent("830101104077");
        tempTokenFor("t-st", student);
        com.barath.common.dto.OnboardingForm studentForm = onboardingService.form("t-st");
        assertEquals("STUDENT", studentForm.getKind());
        assertTrue(studentForm.getAskGender());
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
                "Staff Jane", "FEMALE", "jane@gcek.ac.in", "password123", "differentPassword", null
        );

        assertThrows(ValidationException.class, () -> onboardingService.completeOnboarding(tempToken, request));
    }

    private StudentEntity newStudent(String id) {
        return new StudentEntity(id, "Student", "old-hash", "CSE", 2, "MALE",
                false, "NONE", false, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
    }

    private void tempTokenFor(String token, StudentEntity student) {
        when(jwtUtils.validateToken(token)).thenReturn(true);
        when(jwtUtils.isTempToken(token)).thenReturn(true);
        when(jwtUtils.getUserIdFromToken(token)).thenReturn(student.getId());
        when(userRepository.findById(student.getId())).thenReturn(Optional.of(student));
    }

    @Test
    @DisplayName("A student must give a mobile number to complete the profile")
    void completeOnboarding_student_withoutPhone_isRefused() {
        StudentEntity student = newStudent("22CS101");
        tempTokenFor("t1", student);
        OnboardingRequest request = new OnboardingRequest(
                "STUDENT A", "MALE", "a@gcek.ac.in", "password123", "password123", "  "
        );

        ValidationException e = assertThrows(ValidationException.class, () -> onboardingService.completeOnboarding("t1", request));
        assertEquals("Enter your mobile number", e.getMessage());
        assertFalse(student.isProfileComplete());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("A student's mobile number must be a valid 10-digit Indian number")
    void completeOnboarding_student_invalidPhone_isRefused() {
        StudentEntity student = newStudent("22CS102");
        tempTokenFor("t2", student);
        OnboardingRequest request = new OnboardingRequest(
                "STUDENT B", "MALE", "b@gcek.ac.in", "password123", "password123", "12345"
        );

        assertThrows(ValidationException.class, () -> onboardingService.completeOnboarding("t2", request));
        assertNull(student.getPhoneNumber());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("A student's mobile number is stored as 10 digits")
    void completeOnboarding_student_storesNormalizedPhone() {
        StudentEntity student = newStudent("22CS103");
        tempTokenFor("t3", student);
        when(userRepository.findByEmail("c@gcek.ac.in")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("new-hash");
        SessionEntity session = new SessionEntity("sess-103", "22CS103", "onboarding_device", "", true, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(sessionRepository.save(any(SessionEntity.class))).thenReturn(session);
        when(jwtUtils.generateToken(anyString(), anyString(), anyString())).thenReturn("access");

        OnboardingRequest request = new OnboardingRequest(
                "STUDENT C", "male", "c@gcek.ac.in", "password123", "password123", "+91 98765-43210"
        );
        OnboardingResponse response = onboardingService.completeOnboarding("t3", request);

        assertTrue(response.getSuccess());
        assertEquals("9876543210", student.getPhoneNumber());
        assertTrue(student.isProfileComplete());
    }
}
