package com.barath.gceshostelserver.service;

import com.barath.common.dto.MealTime;
import com.barath.common.dto.ReviewRequest;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity;
import com.barath.gceshostelserver.data.entity.json.DailyMeals;
import com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson;
import com.barath.gceshostelserver.repository.MenuReviewRepository;
import com.barath.gceshostelserver.repository.StudentRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository;
import com.barath.gceshostelserver.repository.WeeklyMenuRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Menu review workflows:
 * <ul>
 *   <li>WF-HAPPY-08 — student posts a menu review</li>
 *   <li>WF-ABUSE-06 — stored XSS in review text is sanitized (HTML tags stripped)</li>
 *   <li>Rejection rules — not opted-in, already reviewed, future meal</li>
 * </ul>
 */
@ContextConfiguration(classes = {MenuReviewService.class})
@ExtendWith(SpringExtension.class)
@Tag("service")
class MenuReviewServiceTest {

    @Autowired private MenuReviewService menuReviewService;

    @MockitoBean private MenuReviewRepository repository;
    @MockitoBean private WeeklyMenuRepository menuRepository;
    @MockitoBean private StudentRepository studentRepository;
    @MockitoBean private WeeklyDietPlanRepository dietPlanRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private com.barath.gceshostelserver.service.messreduction.MessReductionAwayService away;

    @Test
    void approvedLeaveRejectsReviewEvenBeforeAttendanceJobRuns() {
        org.mockito.Mockito.doThrow(new IllegalArgumentException("Away"))
            .when(away).requireNotLocked("s-1", "Meal reviews");
        assertThrows(IllegalArgumentException.class,
            () -> menuReviewService.submitReview("s-1", request("Food was ok")));
        org.mockito.Mockito.verifyNoInteractions(repository);
    }

    private StudentEntity student;
    private WeeklyDietPlanEntity dietPlan;

    @BeforeEach
    void setUp() {
        student = new StudentEntity("s-1", "Student", "hash", "CSE", 2, "MALE",
                true, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>()); // attendance = true (registered for mess)

        DailyMeals all = new DailyMeals(true, true, true);
        WeeklyDietPlanJson json = new WeeklyDietPlanJson(all, all, all, all, all, all, all);
        dietPlan = new WeeklyDietPlanEntity("s-1", student, json);

        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));
        when(dietPlanRepository.findById("s-1")).thenReturn(Optional.of(dietPlan));
        when(repository.existsByStudentIdAndReviewDateAndMealTime(anyString(),
                any(LocalDate.class), any(MealTime.class))).thenReturn(false);
    }

    private ReviewRequest request(String comment) {
        // Yesterday -> skips the "review opens at HH:mm" real-clock window and is not in the future.
        return new ReviewRequest("s-1", "BREAKFAST", LocalDate.now().minusDays(1).toString(), 4, comment);
    }

    @Test
    @DisplayName("WF-HAPPY-08: an eligible student posts a review successfully")
    void eligibleStudent_submitsReview() {
        String msg = menuReviewService.submitReview("s-1", new ReviewRequest(
                "s-1", "BREAKFAST", LocalDate.now().minusDays(1).toString(), 5, "Great breakfast"));

        assertNotNull(msg);
        verify(repository).save(any(com.barath.gceshostelserver.data.entity.MenuReviewEntity.class));
    }

    @Test
    @DisplayName("WF-ABUSE-06: script tag in the review comment is stripped (no stored XSS)")
    void submitReviewWithScriptComment_isSanitized() {
        menuReviewService.submitReview("s-1", request("<script>alert(1)</script>Nice meal"));

        ArgumentCaptor<com.barath.gceshostelserver.data.entity.MenuReviewEntity> captor =
                ArgumentCaptor.forClass(com.barath.gceshostelserver.data.entity.MenuReviewEntity.class);
        verify(repository).save(captor.capture());

        String stored = captor.getValue().getComment();
        assertNotNull(stored);
        assertFalse(stored.contains("<script>"), "HTML tags must be stripped, got: " + stored);
        assertTrue(stored.contains("Nice meal"));
    }

    @Test
    @DisplayName("Not opted into the meal -> rejected")
    void notOptedIn_rejected() {
        // Override diet plan so breakfast is opted OUT for the review day.
        DailyMeals off = new DailyMeals(false, false, false);
        WeeklyDietPlanJson json = new WeeklyDietPlanJson(off, off, off, off, off, off, off);
        when(dietPlanRepository.findById("s-1")).thenReturn(Optional.of(
                new WeeklyDietPlanEntity("s-1", student, json)));

        assertThrows(IllegalArgumentException.class,
                () -> menuReviewService.submitReview("s-1", request("Food was ok")));
    }

    @Test
    @DisplayName("WF-NEG busy: already reviewed the same meal -> rejected")
    void duplicateReview_rejected() {
        when(repository.existsByStudentIdAndReviewDateAndMealTime(anyString(),
                any(LocalDate.class), any(MealTime.class))).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> menuReviewService.submitReview("s-1", request("Second review")));
        verify(repository, never()).save(any());
    }
}