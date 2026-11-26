package com.barath.gceshostelserver.service;

import com.barath.common.data.ComplaintType;
import com.barath.common.dto.ComplaintActionResponse;
import com.barath.common.dto.CreateComplaintRequest;
import com.barath.common.dto.UpdateComplaintStatusRequest;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.common.exception.ResourceNotFoundException;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.data.entity.ComplaintEntity;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.repository.ComplaintRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.util.AfterCommitExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Complaint lifecycle / authorization workflows:
 * <ul>
 *   <li>WF-HAPPY-06 — warden updates complaint status</li>
 *   <li>WF-ALT-07 — resolve/reject with remarks</li>
 *   <li>WF-STATE-01 — PENDING -> IN_PROGRESS -> RESOLVED lifecycle</li>
 *   <li>WF-NEG-07 — unauthorized staff role cannot manage complaints</li>
 *   <li>WF-BOUND-01 — description at the 1000-char DB boundary</li>
 * </ul>
 */
@ContextConfiguration(classes = {ComplaintService.class, ComplaintServiceTest.EventCaptureConfig.class})
@ExtendWith(SpringExtension.class)
@Tag("service")
class ComplaintServiceTest {

    @TestConfiguration
    static class EventCaptureConfig {

        static class Captured {
            final java.util.List<com.barath.gceshostelserver.event.ComplaintCreatedEvent> events =
                    new CopyOnWriteArrayList<>();
        }

        @Bean
        Captured captured() {
            return new Captured();
        }

        @Bean
        org.springframework.context.ApplicationListener<org.springframework.context.PayloadApplicationEvent<com.barath.gceshostelserver.event.ComplaintCreatedEvent>> captureListener(
                Captured captured) {
            return event -> captured.events.add(event.getPayload());
        }
    }

    @Autowired private ComplaintService complaintService;

    @Autowired private EventCaptureConfig.Captured captured;

    @MockitoBean private ComplaintRepository complaintRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private org.springframework.context.ApplicationEventPublisher eventPublisher;
    @MockitoBean private AfterCommitExecutor afterCommitExecutor;
    @MockitoBean private com.barath.gceshostelserver.sse.SseEmitterManager sseEmitterManager;

    private StudentEntity student;
    private StaffEntity staAdmin;

    @BeforeEach
    void setUp() {
        student = new StudentEntity("s-1", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        staAdmin = new StaffEntity("staff-a", "Admin", "hash", "STAFF_ADMIN",
                null, null, null);
        captured.events.clear();
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-06 — create complaint
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-06: student registers a PENDING complaint")
    void studentCreatesComplaint_persistedAsPending() {
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));

        ComplaintActionResponse resp = complaintService.createComplaint("s-1",
                new CreateComplaintRequest(ComplaintType.ELECTRIC, "Lights not working in room 201", "Room 201"));

        assertTrue(resp.getSuccess());
        verify(complaintRepository).save(any(ComplaintEntity.class));
        assertEquals(1, captured.events.size());
        assertEquals("Lights not working in room 201",
                captured.events.get(0).getComplaintDescription());
    }

    @Test
    @DisplayName("WF-NEG-09 / empty description is rejected with ValidationException")
    void createComplaint_blankDescription_rejected() {
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));

        assertThrows(ValidationException.class, () -> complaintService.createComplaint("s-1",
                new CreateComplaintRequest(ComplaintType.ELECTRIC, "   ", null)));
        verify(complaintRepository, never()).save(any());
    }

    @Test
    @DisplayName("WF-BOUND-01: a 1001-char description passes service validation (DB would truncate) - documents gap")
    void createComplaint_over1000Chars_serviceAccepts() {
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));
        String veryLong = "x".repeat(1001);

        // Service layer does NOT enforce the 1000-char column limit -> accepted (DB is the failing layer).
        assertDoesNotThrow(() -> complaintService.createComplaint("s-1",
                new CreateComplaintRequest(ComplaintType.ELECTRIC, veryLong, null)));
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-06 / WF-ALT-07 / WF-STATE-01 — status updates
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-06: STAFF_ADMIN sets IN_PROGRESS with remarks")
    void updateStatus_inProgress_savesRemarks() {
        when(userRepository.findById("staff-a")).thenReturn(Optional.of(staAdmin));
        ComplaintEntity c = new ComplaintEntity(7L, ComplaintType.ELECTRIC,
                "desc", "loc", "PENDING", student, null,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(7L)).thenReturn(c);

        ComplaintActionResponse resp = complaintService.updateComplaintStatus("staff-a",
                new UpdateComplaintStatusRequest(7L, "IN_PROGRESS", "Inspecting today"));

        assertTrue(resp.getSuccess());
        assertEquals("IN_PROGRESS", c.getStatus());
        assertEquals("Inspecting today", c.getAdminRemarks());
        assertEquals("staff-a", c.getAssignedStaff().getId());
        // Not resolved yet — resolvedAt stays clear until RESOLVED/REJECTED
        assertNull(c.getResolvedAt());
    }

    @Test
    @DisplayName("WF-STATE-01: IN_PROGRESS -> RESOLVED records resolvedAt")
    void resolveComplaint_recordsResolvedAt() {
        when(userRepository.findById("staff-a")).thenReturn(Optional.of(staAdmin));
        ComplaintEntity c = new ComplaintEntity(2L, ComplaintType.ELECTRIC,
                "desc", null, "IN_PROGRESS", student,
                staAdmin, java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(2L)).thenReturn(c);

        complaintService.updateComplaintStatus("staff-a",
                new UpdateComplaintStatusRequest(2L, "RESOLVED", "fixed"));

        assertEquals("RESOLVED", c.getStatus());
        assertNotNull(c.getResolvedAt());
    }

    @Test
    @DisplayName("WF-ALT-07: REJECTED status with a reason is stored")
    void rejectComplaint_keepsReason() {
        when(userRepository.findById("staff-a")).thenReturn(Optional.of(staAdmin));
        ComplaintEntity c = new ComplaintEntity(1L, ComplaintType.ELECTRIC,
                "desc", null, "PENDING", student, null,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(1L)).thenReturn(c);

        ComplaintActionResponse resp = complaintService.updateComplaintStatus("staff-a",
                new UpdateComplaintStatusRequest(1L, "REJECTED", "Not a valid request"));

        assertEquals("REJECTED", c.getStatus());
        assertEquals("Not a valid request", c.getAdminRemarks());
        assertNotNull(c.getResolvedAt());
    }

    @Test
    @DisplayName("Invalid status value is rejected by ValidationException")
    void invalidStatus_rejected() {
        when(userRepository.findById("staff-a")).thenReturn(Optional.of(staAdmin));
        ComplaintEntity c = new ComplaintEntity(1L, ComplaintType.ELECTRIC,
                "desc", null, "PENDING", student, null,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(1L)).thenReturn(c);

        assertThrows(ValidationException.class, () -> complaintService.updateComplaintStatus("staff-a",
                new UpdateComplaintStatusRequest(1L, "BOGUS", null)));
    }

    @Test
    @DisplayName("Missing complaint -> ResourceNotFoundException")
    void updateStatus_missingComplaint_throws() {
        when(userRepository.findById("staff-a")).thenReturn(Optional.of(staAdmin));
        when(complaintRepository.findByIdWithDetails(99L)).thenReturn(null);

        assertThrows(ResourceNotFoundException.class, () -> complaintService.updateComplaintStatus("staff-a",
                new UpdateComplaintStatusRequest(99L, "RESOLVED", null)));
    }

    @Test
    @DisplayName("WF-NEG-07 (GAP): STAFF_WARDEN is not in the allowed list -> PermissionDenied")
    void staleWarden_notAuthorized() {
        StaffEntity warden = new StaffEntity("warden-1", "Warden", "hash", "STAFF_WARDEN", "MALE", null, null);
        when(userRepository.findById("warden-1")).thenReturn(Optional.of(warden));

        assertThrows(PermissionDeniedException.class, () -> complaintService.updateComplaintStatus("warden-1",
                new UpdateComplaintStatusRequest(1L, "IN_PROGRESS", null)));
    }

    @Test
    @DisplayName("WF-ABUSE-10 (GAP): an authorized staff can update any complaint — no gender-scope check")
    void updateStatus_noGenderScoping() {
        // STAFF_MAINTENANCE is authorized; the service does NOT scope complaints by
        // gender. A male staff member can update a female student's complaint directly.
        StaffEntity anyGenderAdmin = new StaffEntity("staff-m", "Admin", "hash", "STAFF_MAINTENANCE", "MALE", null, null);
        when(userRepository.findById("staff-m")).thenReturn(Optional.of(anyGenderAdmin));

        StudentEntity femaleStudent = new StudentEntity("s-9", "Female Student", "hash", "CSE", 2, "FEMALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        ComplaintEntity c = new ComplaintEntity(9L, ComplaintType.ELECTRIC,
                "desc", "Room 5", "PENDING", femaleStudent, null,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(9L)).thenReturn(c);

        // Actual behaviour: no gender scoping is applied to the update.
        ComplaintActionResponse resp = complaintService.updateComplaintStatus("staff-m",
                new UpdateComplaintStatusRequest(9L, "IN_PROGRESS", "ok"));

        assertEquals("IN_PROGRESS", c.getStatus());
        assertTrue(resp.getSuccess());
    }

    @Test
    @DisplayName("WF-ABUSE-12: adminRemarks with an HTML tag is stored as-is (no sanitization)")
    void adminRemarks_xss_storedRaw() {
        when(userRepository.findById("staff-a")).thenReturn(Optional.of(staAdmin));
        var c = new ComplaintEntity(3L, ComplaintType.ELECTRIC,
                "desc", null, "PENDING", student, null,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(3L)).thenReturn(c);

        String injection = "<img src=x onerror=alert(1)>";
        complaintService.updateComplaintStatus("staff-a",
                new UpdateComplaintStatusRequest(3L, "REJECTED", injection));

        // The service stores the raw string unchanged; rendering layers must HTML-escape.
        assertEquals(injection, c.getAdminRemarks());
    }

    @Test
    @DisplayName("Student resolves own IN_PROGRESS complaint -> RESOLVED + resolvedAt set")
    void resolveByStudent_ownComplaint_resolves() {
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));
        ComplaintEntity c = new ComplaintEntity(10L, ComplaintType.ELECTRIC,
                "fan broken", "Room 101", "IN_PROGRESS", student, staAdmin,
                java.time.LocalDateTime.now(), null, "Replaced capacitor");
        when(complaintRepository.findByIdWithDetails(10L)).thenReturn(c);

        ComplaintActionResponse resp = complaintService.resolveByStudent("s-1", 10L);

        assertTrue(resp.getSuccess());
        assertEquals("RESOLVED", c.getStatus());
        assertNotNull(c.getResolvedAt());
        verify(complaintRepository).save(c);
    }

    @Test
    @DisplayName("Student cannot resolve another student's complaint")
    void resolveByStudent_otherStudent_throwsPermissionDenied() {
        StudentEntity other = new StudentEntity("s-2", "Other", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("s-2")).thenReturn(Optional.of(other));
        ComplaintEntity c = new ComplaintEntity(10L, ComplaintType.ELECTRIC,
                "fan broken", "Room 101", "IN_PROGRESS", student, staAdmin,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(10L)).thenReturn(c);

        assertThrows(PermissionDeniedException.class, () -> complaintService.resolveByStudent("s-2", 10L));
        verify(complaintRepository, never()).save(any());
    }

    @Test
    @DisplayName("Student withdraws own PENDING complaint -> deleted")
    void withdrawComplaint_pending_deletes() {
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));
        ComplaintEntity c = new ComplaintEntity(11L, ComplaintType.GENERAL,
                "noise", null, "PENDING", student, null,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(11L)).thenReturn(c);

        ComplaintActionResponse resp = complaintService.withdrawComplaint("s-1", 11L);

        assertTrue(resp.getSuccess());
        verify(complaintRepository).delete(c);
    }

    @Test
    @DisplayName("Student cannot withdraw IN_PROGRESS complaint")
    void withdrawComplaint_inProgress_throwsValidation() {
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));
        ComplaintEntity c = new ComplaintEntity(12L, ComplaintType.ELECTRIC,
                "switch", null, "IN_PROGRESS", student, staAdmin,
                java.time.LocalDateTime.now(), null, null);
        when(complaintRepository.findByIdWithDetails(12L)).thenReturn(c);

        assertThrows(ValidationException.class, () -> complaintService.withdrawComplaint("s-1", 12L));
        verify(complaintRepository, never()).delete(any());
    }
}