package com.barath.gceshostelserver.service;


import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

import com.barath.gceshostelserver.repository.*;
import com.barath.gceshostelserver.data.entity.*;
import com.barath.gceshostelserver.data.entity.json.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive tests for {@link SmartFoodSchedulerService}.
 *
 * Design Decisions:
 * <ul>
 *   <li>Scheduling is disabled via {@link TestPropertySource} to prevent task overlaps.</li>
 *   <li>{@link LocalDate#now()} is mocked using {@link MockedStatic} with {@link Mockito#CALLS_REAL_METHODS}
 *       to test logic across different days of the week deterministically while allowing utility methods
 *       like {@code LocalDate.of()} to function normally.</li>
 *   <li>Snapshot calculations are verified by assertions on the {@link DailyMessStatsEntity} structure.</li>
 *   <li>FCM notifications are verified for multicasting and correct message content.</li>
 * </ul>
 */
@ContextConfiguration(classes = {SmartFoodSchedulerService.class})
@TestPropertySource(properties = "spring.task.scheduling.enabled=false")
@DisabledInAotMode
@ExtendWith(SpringExtension.class)
@Tag("service")
class SmartFoodSchedulerServiceTest {

    @Autowired
    private SmartFoodSchedulerService schedulerService;

    @MockitoBean private StudentDailyStatusRepository studentDailyStatusRepository;
    @MockitoBean private DailyMessStatsRepository dailyMessStatsRepository;
    @MockitoBean private StudentRepository studentRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private NotificationLogRepository notificationLogRepository;
    @MockitoBean private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @MockitoBean private MenuTokenRepository menuTokenRepository;
    @MockitoBean private SystemSettingsRepository systemSettingsRepository;

    @Nested
    @DisplayName("resetDailyStatus()")
    class ResetDailyStatusTests {

        @Test
        @DisplayName("Resets to Wednesday when today is Monday (today + 2)")
        void resetsToWednesday_whenTodayIsMonday() {
            LocalDate monday = LocalDate.of(2026, 4, 6);
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(monday);

                schedulerService.resetDailyStatus();

                verify(studentDailyStatusRepository).resetToWednesday();
                verify(studentDailyStatusRepository).resetIsVerified();
            }
        }

        @Test
        @DisplayName("Resets to Monday when today is Saturday (cycles around)")
        void resetsToMonday_whenTodayIsSaturday() {
            LocalDate saturday = LocalDate.of(2026, 4, 11);
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(saturday);

                schedulerService.resetDailyStatus();

                verify(studentDailyStatusRepository).resetToMonday();
                verify(studentDailyStatusRepository).resetIsVerified();
            }
        }

        @Test
        @DisplayName("Fails and alerts admins on exception")
        void alertsAdmins_onException() {
            LocalDate anyDay = LocalDate.of(2026, 4, 10);
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(LocalDate::now).thenReturn(anyDay);
                
                doThrow(new RuntimeException("DB Connection Failed"))
                        .when(studentDailyStatusRepository).resetIsVerified();
                
                when(studentRepository.findAllAdminTokens()).thenReturn(List.of("admin-token"));

                assertThrows(RuntimeException.class, () -> schedulerService.resetDailyStatus());

                verify(fcmService).sendMulticastNotification(
                        eq(List.of("admin-token")),
                        eq("Daily Reset Failed"),
                        anyString(),
                        anyMap()
                );
            }
        }
    }

    @Nested
    @DisplayName("resetPassedDayTokens()")
    class ResetPassedDayTokensTests {

        @Test
        @DisplayName("Resets Monday tokens at midnight on Tuesday (yesterday was Monday)")
        void resetsPassedDayTokens() {
            LocalDate tuesday = LocalDate.of(2026, 4, 7); // Tuesday
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(tuesday);

                schedulerService.resetPassedDayTokens();

                verify(jdbcTemplate, times(2)).update(anyString(), eq("MONDAY"));
            }
        }
    }

    @Nested
    @DisplayName("takeSnapshot()")
    class TakeSnapshotTests {

        @Test
        @DisplayName("Skips snapshot if it already exists for tomorrow")
        void skipsIfAlreadyExists() {
            LocalDate today = LocalDate.of(2026, 4, 10);
            LocalDate tomorrow = today.plusDays(1);
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(today);
                mockedDate.when(LocalDate::now).thenReturn(today);
                
                when(dailyMessStatsRepository.existsByDate(tomorrow)).thenReturn(true);

                schedulerService.takeSnapshot();

                verify(dailyMessStatsRepository, never()).save(any());
            }
        }

        @Test
        @DisplayName("Calculates totals correctly (Male/Female Active + Passive)")
        void calculatesCorrectTotals() {
            LocalDate today = LocalDate.of(2026, 4, 10); // Friday
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(today);
                mockedDate.when(LocalDate::now).thenReturn(today);
                
                // Active Verified Counts
                when(studentDailyStatusRepository.countVerifiedNextDayBreakfastByGender(anyCollection(), anyCollection()))
                        .thenReturn(List.of(new Object[]{"MALE", 10}, new Object[]{"FEMALE", 15}));
                when(studentDailyStatusRepository.countVerifiedNextDayLunchByGender(anyCollection(), anyCollection()))
                        .thenReturn(List.of(new Object[]{"MALE", 20}, new Object[]{"FEMALE", 25}));
                when(studentDailyStatusRepository.countVerifiedNextDayDinnerByGender(anyCollection(), anyCollection()))
                        .thenReturn(List.of(new Object[]{"MALE", 30}, new Object[]{"FEMALE", 35}));

                // Passive Default Counts (for Saturday tomorrow)
                when(studentRepository.countUnverifiedDefaultsSaturday(anyCollection(), anyCollection()))
                        .thenReturn(List.of(
                                new Object[]{"MALE", 5, 2, 8, 10},
                                new Object[]{"FEMALE", 3, 4, 6, 15}
                        ));

                when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(anyString(), any()))
                        .thenReturn(false);
                when(studentRepository.findAllAdminTokens()).thenReturn(Collections.emptyList());

                schedulerService.takeSnapshot();

                ArgumentCaptor<DailyMessStatsEntity> captor = ArgumentCaptor.forClass(DailyMessStatsEntity.class);
                verify(dailyMessStatsRepository).save(captor.capture());

                DailyMessStatsJson stats = captor.getValue().getStats();
                assertEquals(15, stats.getMale().getBreakfast().getTotal()); // 10 + 5
                assertEquals(29, stats.getFemale().getLunch().getTotal());   // 25 + 4
                assertEquals(25, stats.getUnverified());                     // 10 + 15
            }
        }

        @Test
        @DisplayName("Sends snapshot notification to admins with summary")
        void sendsNotificationToAdmins() {
            LocalDate today = LocalDate.of(2026, 4, 10);
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(today);

                when(dailyMessStatsRepository.existsByDate(any())).thenReturn(false);
                when(studentDailyStatusRepository.countVerifiedNextDayBreakfastByGender(anyCollection(), anyCollection())).thenReturn(Collections.emptyList());
                when(studentDailyStatusRepository.countVerifiedNextDayLunchByGender(anyCollection(), anyCollection())).thenReturn(Collections.emptyList());
                when(studentDailyStatusRepository.countVerifiedNextDayDinnerByGender(anyCollection(), anyCollection())).thenReturn(Collections.emptyList());
                when(studentRepository.countUnverifiedDefaultsSaturday(anyCollection(), anyCollection())).thenReturn(Collections.emptyList());

                List<String> adminTokens = List.of("admin1", "admin2");
                when(studentRepository.findAllAdminTokens()).thenReturn(adminTokens);
                when(notificationLogRepository.existsByNotificationTypeAndReferenceDate("SNAPSHOT_NOTIFICATION", today))
                        .thenReturn(false);

                schedulerService.takeSnapshot();

                verify(fcmService).sendMulticastNotification(
                        eq(adminTokens),
                        eq("Food Count Snapshot"),
                        contains("Verified: 0"),
                        argThat(map -> map.get("screen").equals("viewStatus"))
                );
            }
        }
    }

    @Nested
    @DisplayName("Reminders")
    class ReminderTests {

        @Test
        @DisplayName("Unverified reminders (08:00/09:00/10:00) send to unverified tokens")
        void unverifiedReminders_sendToUnverifiedStudents() {
            LocalDate today = LocalDate.of(2026, 4, 10);
            try (MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(today);
                
                when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(startsWith("UNVERIFIED"), any()))
                        .thenReturn(false);
                when(studentRepository.findUnverifiedPresentTokens(anyCollection(), anyCollection())).thenReturn(List.of("u1"));

                schedulerService.sendUnverifiedReminder(); // 08:00
                schedulerService.sendUnverifiedReminder0900(); // 09:00

                verify(fcmService, times(2)).sendMulticastDataMessage(
                        eq(List.of("u1")),
                        anyMap()
                );
            }
        }

        @Test
        @DisplayName("sendBeforeTokenLockReminder() reminds students ~6 hours before a token's closing deadline")
        void sendBeforeTokenLockReminder_sendsNotification() {
            LocalDateTime now = LocalDateTime.of(2026, 4, 11, 12, 0); // Saturday noon (IST)
            try (MockedStatic<LocalDateTime> mockedDateTime =
                         mockStatic(LocalDateTime.class, CALLS_REAL_METHODS);
                 MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {

                mockedDateTime.when(() -> LocalDateTime.now(any(ZoneId.class))).thenReturn(now);
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(now.toLocalDate());

                // Meal on SUNDAY (2026-04-12). Closing day SATURDAY (2026-04-11) at 18:00,
                // i.e. exactly 6 hours after "now" → inside the [5h, 7h) reminder window.
                MenuTokenEntity token = new MenuTokenEntity(
                        1L, "Chicken Special", "SUNDAY", com.barath.common.dto.MealTime.LUNCH,
                        false, "SATURDAY", LocalTime.of(18, 0)
                );
                when(menuTokenRepository.findAll()).thenReturn(List.of(token));

                when(studentRepository.findAllPresentStudentTokens())
                        .thenReturn(List.of("fcm-token-1"));

                when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(anyString(), any()))
                        .thenReturn(false);

                schedulerService.sendBeforeTokenLockReminder();

                verify(fcmService).sendMulticastNotification(
                        eq(List.of("fcm-token-1")),
                        eq("Token Locking Soon"),
                        contains("Chicken Special"),
                        argThat(map -> "token".equals(map.get("screen")))
                );
            }
        }

        @Test
        @DisplayName("reminder body shows the actual closing date when it falls on the next calendar day")
        void sendBeforeTokenLockReminder_usesActualDateAfterMidnight() {
            // Saturday 23:30. Closing is 6 hours later → SUNDAY 05:30.
            LocalDateTime now = LocalDateTime.of(2026, 4, 11, 23, 30);
            try (MockedStatic<LocalDateTime> mockedDateTime =
                         mockStatic(LocalDateTime.class, CALLS_REAL_METHODS);
                 MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {

                mockedDateTime.when(() -> LocalDateTime.now(any(ZoneId.class))).thenReturn(now);
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(now.toLocalDate());

                // Meal on MONDAY (2026-04-13). Closing day SUNDAY (2026-04-12)
                // at 05:30 → effectively the next calendar morning after "now".
                MenuTokenEntity token = new MenuTokenEntity(
                        1L, "Chicken Special", "MONDAY", com.barath.common.dto.MealTime.LUNCH,
                        false, "SUNDAY", LocalTime.of(5, 30)
                );
                when(menuTokenRepository.findAll()).thenReturn(List.of(token));
                when(studentRepository.findAllPresentStudentTokens()).thenReturn(List.of("u1"));
                when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(anyString(), any()))
                        .thenReturn(false);

                schedulerService.sendBeforeTokenLockReminder();

                verify(fcmService).sendMulticastNotification(
                        eq(List.of("u1")),
                        eq("Token Locking Soon"),
                        contains("2026-04-12"),
                        anyMap()
                );
            }
        }

        @Test
        @DisplayName("a failed sendMulticastNotification is rethrown so notification log is not committed")
        void sendBeforeTokenLockReminder_rethrowsWhenSendFails() {
            LocalDateTime now = LocalDateTime.of(2026, 4, 11, 12, 0);
            try (MockedStatic<LocalDateTime> mockedDateTime =
                         mockStatic(LocalDateTime.class, CALLS_REAL_METHODS);
                 MockedStatic<LocalDate> mockedDate = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {

                mockedDateTime.when(() -> LocalDateTime.now(any(ZoneId.class))).thenReturn(now);
                mockedDate.when(() -> LocalDate.now(any(ZoneId.class))).thenReturn(now.toLocalDate());

                MenuTokenEntity token = new MenuTokenEntity(
                        1L, "Chicken Special", "SUNDAY", com.barath.common.dto.MealTime.LUNCH,
                        false, "SATURDAY", LocalTime.of(18, 0)
                );
                when(menuTokenRepository.findAll()).thenReturn(List.of(token));
                when(studentRepository.findAllPresentStudentTokens()).thenReturn(List.of("u1"));
                when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(anyString(), any()))
                        .thenReturn(false);
                doThrow(new RuntimeException("firebase down"))
                        .when(fcmService).sendMulticastNotification(anyList(), anyString(), anyString(), anyMap());

                assertThrows(RuntimeException.class,
                        () -> schedulerService.sendBeforeTokenLockReminder());

                verify(fcmService).sendMulticastNotification(
                        anyList(), anyString(), anyString(), anyMap());
            }
        }
    }
}
