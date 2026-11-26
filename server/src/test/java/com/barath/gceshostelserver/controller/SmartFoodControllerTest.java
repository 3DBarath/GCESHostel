package com.barath.gceshostelserver.controller;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.LocalDate;
import java.util.Optional;

import com.barath.common.dto.DailyStatusRequest;
import com.barath.common.dto.DailyStatusResponse;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.repository.*;
import com.barath.gceshostelserver.data.entity.*;
import com.barath.gceshostelserver.service.SmartFoodDailyStatusService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ContextConfiguration(classes = {SmartFoodController.class, SmartFoodDailyStatusService.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class SmartFoodControllerTest {

    @Autowired
    private SmartFoodController smartFoodController;

    @MockitoBean private WeeklyDietPlanRepository weeklyDietPlanRepository;
    @MockitoBean private StudentDailyStatusRepository studentDailyStatusRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private DailyMessStatsRepository dailyMessStatsRepository;
    @MockitoBean private MessWastageRepository messWastageRepository;
    @MockitoBean private StudentTokenHistoryRepository studentTokenHistoryRepository;

    @Test
    @DisplayName("updateNextDayStatus throws ValidationException during 11:00 AM - 12:00 PM lockout window")
    void throwsLockoutException_whenHourIs11() {
        LocalDateTime lockoutTime = LocalDateTime.of(2026, 4, 10, 11, 30, 0);
        try (MockedStatic<LocalDateTime> mockedDateTime = mockStatic(LocalDateTime.class, CALLS_REAL_METHODS)) {
            mockedDateTime.when(() -> LocalDateTime.now(any(ZoneId.class))).thenReturn(lockoutTime);

            DailyStatusRequest request = new DailyStatusRequest("user1", true, true, true);
            assertThrows(ValidationException.class, () -> smartFoodController.updateNextDayStatus("user1", request));
        }
    }

    @Test
    @DisplayName("updateNextDayStatus proceeds normally outside 11:00 AM - 12:00 PM lockout window")
    void proceedsNormally_whenHourIsNot11() {
        LocalDateTime normalTime = LocalDateTime.of(2026, 4, 10, 10, 30, 0);
        try (MockedStatic<LocalDateTime> mockedDateTime = mockStatic(LocalDateTime.class, CALLS_REAL_METHODS)) {
            mockedDateTime.when(() -> LocalDateTime.now(any(ZoneId.class))).thenReturn(normalTime);

            StudentEntity student = mock(StudentEntity.class);
            when(student.getId()).thenReturn("user1");
            when(userRepository.findById("user1")).thenReturn(Optional.of(student));
            
            StudentDailyStatusEntity statusEntity = new StudentDailyStatusEntity("user1", student, false, false, false, false, 0);
            when(studentDailyStatusRepository.findById("user1")).thenReturn(Optional.of(statusEntity));

            DailyStatusRequest request = new DailyStatusRequest("user1", true, true, true);
            ResponseEntity<DailyStatusResponse> response = smartFoodController.updateNextDayStatus("user1", request);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            verify(studentDailyStatusRepository).save(any(StudentDailyStatusEntity.class));
        }
    }
}
