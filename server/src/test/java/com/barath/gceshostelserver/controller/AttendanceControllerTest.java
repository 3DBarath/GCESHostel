package com.barath.gceshostelserver.controller;

import com.barath.common.dto.AttendanceRequest;
import com.barath.common.dto.MessageResponse;
import com.barath.common.dto.ViewAttendanceResponse;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.common.exception.ResourceNotFoundException;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Controller tests mapping the attendance workflows:
 *
 * <ul>
 *   <li>WF-HAPPY-01 — student marks today's attendance</li>
 *   <li>WF-NEG-01 — double mark (treated as a correction, still one row)</li>
 *   <li>WF-ALT-04 — change Present -> Absent</li>
 *   <li>Permission error paths (non-student / wrong account)</li>
 * </ul>
 */
@ContextConfiguration(classes = {AttendanceController.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class AttendanceControllerTest {

    @Autowired
    private AttendanceController attendanceController;

    @MockitoBean
    private UserRepository userRepository;

    private StudentEntity student;

    @BeforeEach
    void setUp() {
        student = new StudentEntity(
                "std-001", "Test Student", "hashed", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-01 — student marks Present
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-01: student marks Present -> attendance saved true, success returned")
    void marksPresent_updatesAttendance() {
        when(userRepository.findById("s-001")).thenReturn(Optional.of(student));
        when(userRepository.save(any())).thenReturn(student);

        ResponseEntity<MessageResponse> response =
                attendanceController.updateAttendance("s-001", new AttendanceRequest("s-001", true));

        assertEquals(200, response.getStatusCode().value());
        MessageResponse body = response.getBody();
        assertTrue(body.getSuccess());
        assertEquals("Attendance updated", body.getMessage());
        assertTrue(student.getAttendance(), "student.attendance must be flipped to true");
        verify(userRepository).save(student);
    }

    @Test
    @DisplayName("WF-HAPPY-01 edge: marking false sets student.attendance=false")
    void marksAbsent_falsePersisted() {
        student.setAttendance(true);
        when(userRepository.findById("s-001")).thenReturn(Optional.of(student));
        when(userRepository.save(any())).thenReturn(student);

        attendanceController.updateAttendance("s-001", new AttendanceRequest("s-001", false));

        assertFalse(student.getAttendance());
    }

    @Test
    @DisplayName("WF-NEG-01: re-marking same day overwrites the single row (no duplicate records in entity)")
    void remarkOnSameDayUpdatesSameEntity() {
        when(userRepository.findById("s-001")).thenReturn(Optional.of(student));
        when(userRepository.save(any())).thenReturn(student);

        // First mark
        attendanceController.updateAttendance("s-001", new AttendanceRequest("s-001", true));
        // Second toggle on the same day
        ResponseEntity<MessageResponse> second =
                attendanceController.updateAttendance("s-001", new AttendanceRequest("s-001", true));

        assertEquals(200, second.getStatusCode().value());
        // One student entity carries the single attendance boolean -> inherently one row per day.
        // The controller never creates new records on re-mark; it only re-saves the same entity.
        verify(userRepository, times(2)).save(student);
    }

    @Test
    @DisplayName("WF-ALT-04: toggling from Present to Absent persists false")
    void presentToAbsent_persistsFalse() {
        student.setAttendance(true);
        when(userRepository.findById("s-001")).thenReturn(Optional.of(student));
        when(userRepository.save(any())).thenReturn(student);

        attendanceController.updateAttendance("s-001", new AttendanceRequest("s-001", false));

        assertFalse(student.getAttendance());
    }

    // ─────────────────────────────────────────────
    // Permission & error paths
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("Non-student account is blocked from writing attendance (PermissionDenied)")
    void nonStudent_updateAttendance_blocked() {
        StaffEntity staff = new StaffEntity("staff-1", "Warden", "hash", "HEAD", null, null, null);
        when(userRepository.findById("staff-1")).thenReturn(Optional.of(staff));

        assertThrows(PermissionDeniedException.class,
                () -> attendanceController.updateAttendance("staff-1", new AttendanceRequest("staff-1", true)));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Attending unknown user id -> ResourceNotFoundException")
    void unknownUser_throwsResourceNotFound() {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> attendanceController.updateAttendance("missing", new AttendanceRequest("missing", true)));
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-01 step 1 — get today's attendance
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-01: getAttendance with rows returns success + data")
    void getAttendance_withRows_returnsData() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(Map.of("year", 30, "dept", "CSE", "gender", "MALE",
                "totalDeptWise", 60, "presentCount", 25));
        when(userRepository.getAttendanceRaw(List.of(""))).thenReturn(rows);

        ResponseEntity<ViewAttendanceResponse> response = attendanceController.getAttendance();

        assertEquals(200, response.getStatusCode().value());
        ViewAttendanceResponse body = response.getBody();
        assertTrue(body.getSuccess());
        assertEquals("Data Loaded", body.getMessage());
        assertNotNull(body.getAttendanceData());
        assertEquals(1, body.getAttendanceData().size());
        assertEquals(25, body.getAttendanceData().get(0).getPresentCount());
    }

    @Test
    @DisplayName("WF-HAPPY-01: getAttendance with no rows returns 'No Student Data' not success")
    void getToday_noRows_returnsEmptyMessage() {
        when(userRepository.getAttendanceRaw(List.of(""))).thenReturn(new ArrayList<>());

        ResponseEntity<ViewAttendanceResponse> response = attendanceController.getAttendance();

        assertEquals(200, response.getStatusCode().value());
        assertFalse(response.getBody().getSuccess());
        assertEquals("No Student Data Available", response.getBody().getMessage());
    }
}