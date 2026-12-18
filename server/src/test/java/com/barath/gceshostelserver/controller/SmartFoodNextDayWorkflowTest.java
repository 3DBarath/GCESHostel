package com.barath.gceshostelserver.controller;

import com.barath.common.dto.DailyStatusRequest;
import com.barath.common.dto.DailyStatusResponse;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.repository.DailyMessStatsRepository;
import com.barath.gceshostelserver.repository.MessWastageRepository;
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository;
import com.barath.gceshostelserver.service.SmartFoodDailyStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Smart-food "next day meal" confirmation workflows:
 * <ul>
 *   <li>WF-HAPPY-03 — confirm next-day meals (mess count)</li>
 *   <li>WF-ALT-06 — re-confirm / change mind before cutoff</li>
 *   <li>WF-BOUND-02 — submit at the 11:00-12:00 lockout boundary</li>
 * </ul>
 */
@ContextConfiguration(classes = {SmartFoodController.class, SmartFoodDailyStatusService.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class SmartFoodNextDayWorkflowTest {

    @Autowired
    private SmartFoodController controller;

    @MockitoBean private WeeklyDietPlanRepository weeklyDietPlanRepository;
    @MockitoBean private StudentDailyStatusRepository studentDailyStatusRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private DailyMessStatsRepository dailyMessStatsRepository;
    @MockitoBean private MessWastageRepository messWastageRepository;

    private StudentEntity student;
    private StudentDailyStatusEntity status;

    @BeforeEach
    void setUp() {
        student = new StudentEntity(
                "u-1", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        status = new StudentDailyStatusEntity("u-1", student, false, false, false, false, 0);
    }

    private void runAt(LocalDateTime time, Runnable body) {
        try (MockedStatic<LocalDateTime> mocked = mockStatic(LocalDateTime.class, CALLS_REAL_METHODS)) {
            mocked.when(() -> LocalDateTime.now(any(ZoneId.class))).thenReturn(time);
            body.run();
        }
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-03 — confirm breakfast + lunch
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-03: confirm bf+ln leaves dn false and saves the entity")
    void confirmBreakfastAndLunch_savesStatus() {
        runAt(LocalDateTime.of(2026, 8, 10, 10, 30, 0), () -> {
            when(userRepository.findById("u-1")).thenReturn(Optional.of(student));
            when(studentDailyStatusRepository.findById("u-1")).thenReturn(Optional.of(status));

            ResponseEntity<DailyStatusResponse> response = controller.updateNextDayStatus(
                    "u-1", new DailyStatusRequest("u-1", true, true, false));

            assertEquals(200, response.getStatusCode().value());
            DailyStatusResponse body = response.getBody();
            assertTrue(body.getNext_day_bf());
            assertTrue(body.getNext_day_ln());
            assertFalse(body.getNext_day_dn());
            assertTrue(body.getHasConfirmedToday());
            verify(studentDailyStatusRepository).save(any(StudentDailyStatusEntity.class));
        });
    }

    @Test
    @DisplayName("WF-HAPPY-03: today's status endpoint reflects current toggles")
    void getNextDayStatus_returnsToggles() {
        status.setNext_day_bf(false);
        status.setNext_day_ln(false);
        status.setNext_day_dn(false);
        when(userRepository.findById("u-1")).thenReturn(Optional.of(student));
        when(studentDailyStatusRepository.findById("u-1")).thenReturn(Optional.of(status));

        ResponseEntity<DailyStatusResponse> response = controller.getNextDayStatus("u-1", "u-1");

        assertEquals(200, response.getStatusCode().value());
        assertFalse(response.getBody().getNext_day_bf());
        assertFalse(response.getBody().getNext_day_ln());
        assertFalse(response.getBody().getNext_day_dn());
    }

    // ─────────────────────────────────────────────
    // WF-ALT-06 — change mind / re-confirm before cutoff
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-ALT-06: re-confirming with a change just re-saves the new state")
    void reconfirmBeforeCutoff_updatesState() {
        runAt(LocalDateTime.of(2026, 8, 10, 9, 0, 0), () -> {
            when(userRepository.findById("u-1")).thenReturn(Optional.of(student));
            when(studentDailyStatusRepository.findById("u-1")).thenReturn(Optional.of(status));

            // First confirm both bf+ln
            controller.updateNextDayStatus("u-1", new DailyStatusRequest("u-1", true, true, false));
            // Change mind: turn breakfast off
            ResponseEntity<DailyStatusResponse> second = controller.updateNextDayStatus(
                    "u-1", new DailyStatusRequest("u-1", false, true, false));

            assertEquals(200, second.getStatusCode().value());
            assertFalse(second.getBody().getNext_day_bf());
            assertTrue(second.getBody().getNext_day_ln());
            verify(studentDailyStatusRepository, times(2)).save(any(StudentDailyStatusEntity.class));
        });
    }

    // ─────────────────────────────────────────────
    // WF-BOUND-02 — lockout window boundary
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-BOUND-02: submit during 11:00 hour is rejected (lockout)")
    void submitAt1100_rejected() {
        runAt(LocalDateTime.of(2026, 8, 10, 11, 30, 0), () -> {
            assertThrows(ValidationException.class, () ->
                    controller.updateNextDayStatus("u-1", new DailyStatusRequest("u-1", true, true, true)));
            verify(studentDailyStatusRepository, never()).save(any());
        });
    }

    @Test
    @DisplayName("WF-BOUND-02: submit at 12:00 (hour boundary) is accepted")
    void submitAt1200_accepted() {
        runAt(LocalDateTime.of(2026, 8, 10, 12, 0, 0), () -> {
            when(userRepository.findById("u-1")).thenReturn(Optional.of(student));
            when(studentDailyStatusRepository.findById("u-1")).thenReturn(Optional.of(status));

            ResponseEntity<DailyStatusResponse> response = controller.updateNextDayStatus(
                    "u-1", new DailyStatusRequest("u-1", true, true, true));

            assertEquals(200, response.getStatusCode().value());
        });
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-03 step 1 — tomorrow stats
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-03: tomorrow stats aggregate male+female counts")
    void tomorrowStats_aggregates() {
        // rows: [gender, bfTotal, lnTotal, dnTotal, bfVer, lnVer, dnVer, unverified]
        java.util.List<Object[]> rows = new java.util.ArrayList<>();
        rows.add(new Object[]{"MALE", 10L, 8L, 5L, 0L, 0L, 0L, 10L});
        rows.add(new Object[]{"FEMALE", 6L, 6L, 2L, 0L, 0L, 0L, 6L});
        when(studentDailyStatusRepository.getTomorrowAggregatedStatsByGender(anyCollection(), anyCollection())).thenReturn(rows);

        ResponseEntity<com.barath.common.dto.DailyMessStatsDto> response = controller.getTomorrowStats();

        assertEquals(200, response.getStatusCode().value());
        assertEquals(16L, response.getBody().getTotal_bf());
        assertEquals(14L, response.getBody().getTotal_ln());
        assertEquals(7L, response.getBody().getTotal_dn());
        assertEquals(10L, response.getBody().getMale_bf());
        assertEquals(6L, response.getBody().getFemale_bf());
        assertEquals(16L, response.getBody().getTotal_unverified());
    }
}