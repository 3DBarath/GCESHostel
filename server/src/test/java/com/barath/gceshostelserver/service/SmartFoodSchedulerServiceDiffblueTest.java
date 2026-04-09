package com.barath.gceshostelserver.service;

import com.barath.gceshostelserver.data.entity.NotificationLogEntity;
import com.barath.gceshostelserver.repository.*;
import com.diffblue.cover.annotations.ManagedByDiffblue;
import com.diffblue.cover.annotations.MethodsUnderTest;
import com.google.firebase.FirebaseApp;
import kotlin.NoWhenBranchMatchedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.*;

@ContextConfiguration(classes = {SmartFoodSchedulerService.class})
@DisabledInAotMode
@ExtendWith(SpringExtension.class)
class SmartFoodSchedulerServiceDiffblueTest {
    @MockitoBean
    private DailyMessStatsRepository dailyMessStatsRepository;

    @MockitoBean
    private FCMService fCMService;

    @MockitoBean
    private NotificationLogRepository notificationLogRepository;

    @Autowired
    private SmartFoodSchedulerService smartFoodSchedulerService;

    @MockitoBean
    private StudentDailyStatusRepository studentDailyStatusRepository;

    @MockitoBean
    private StudentRepository studentRepository;

    /**
     * Test {@link SmartFoodSchedulerService#resetDailyStatus()}.
     *
     * <ul>
     *   <li>Given {@link StudentDailyStatusRepository} {@link
     *       StudentDailyStatusRepository#resetIsVerified()} does nothing.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#resetDailyStatus()}
     */
    @Test
    @DisplayName(
            "Test resetDailyStatus(); given StudentDailyStatusRepository resetIsVerified() does nothing")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.resetDailyStatus()"})
    void testResetDailyStatus_givenStudentDailyStatusRepositoryResetIsVerifiedDoesNothing() {
        // Arrange
        doNothing().when(studentDailyStatusRepository).resetIsVerified();
        doNothing().when(studentDailyStatusRepository).resetToThursday();

        // Act
        smartFoodSchedulerService.resetDailyStatus();

        // Assert
        verify(studentDailyStatusRepository).resetIsVerified();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName("Test sendEveningReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder() {
        // Arrange
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(true);

        // Act
        smartFoodSchedulerService.sendEveningReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName("Test sendEveningReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder2() {
        // Arrange
        when(studentRepository.findAllPresentStudentTokens())
                .thenThrow(new NoWhenBranchMatchedException());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.sendEveningReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName("Test sendEveningReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder3() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findAllPresentStudentTokens()).thenReturn(stringList);
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenThrow(new NoWhenBranchMatchedException());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.sendEveningReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName("Test sendEveningReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder4() {
        // Arrange
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.sendEveningReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName("Test sendEveningReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder5() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findAllPresentStudentTokens()).thenReturn(stringList);
        doThrow(new NoWhenBranchMatchedException())
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.sendEveningReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Food Confirmation Reminder"),
                        eq("Verify your food status for tomorrow (Friday)."),
                        isA(Map.class));
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <ul>
     *   <li>Given {@link ArrayList#ArrayList()} add empty string.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName("Test sendEveningReminder(); given ArrayList() add empty string")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder_givenArrayListAddEmptyString() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add("");
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findAllPresentStudentTokens()).thenReturn(stringList);
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenThrow(new NoWhenBranchMatchedException());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.sendEveningReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService} {@link FCMService#sendMulticastNotification(List, String,
     *       String, Map)} does nothing.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName(
            "Test sendEveningReminder(); given FCMService sendMulticastNotification(List, String, String, Map) does nothing")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder_givenFCMServiceSendMulticastNotificationDoesNothing() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findAllPresentStudentTokens()).thenReturn(stringList);
        doNothing()
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendEveningReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Food Confirmation Reminder"),
                        eq("Verify your food status for tomorrow (Friday)."),
                        isA(Map.class));
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService#FCMService(UserRepository, FirebaseApp)} with {@link
     *       UserRepository} and {@link FirebaseApp}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName(
            "Test sendEveningReminder(); given FCMService(UserRepository, FirebaseApp) with UserRepository and FirebaseApp")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder_givenFCMServiceWithUserRepositoryAndFirebaseApp() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findAllPresentStudentTokens()).thenReturn(stringList);

        NotificationLogRepository notificationLogRepository = mock(NotificationLogRepository.class);
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), mock(FirebaseApp.class));

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        notificationLogRepository);

        // Act
        smartFoodSchedulerService.sendEveningReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService#FCMService(UserRepository, FirebaseApp)} with {@link
     *       UserRepository} and firebaseApp is {@code null}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName(
            "Test sendEveningReminder(); given FCMService(UserRepository, FirebaseApp) with UserRepository and firebaseApp is 'null'")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder_givenFCMServiceWithUserRepositoryAndFirebaseAppIsNull() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findAllPresentStudentTokens()).thenReturn(stringList);

        NotificationLogRepository notificationLogRepository = mock(NotificationLogRepository.class);
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), null);

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        notificationLogRepository);

        // Act
        smartFoodSchedulerService.sendEveningReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendEveningReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService}.
     *   <li>Then calls {@link StudentRepository#findAllPresentStudentTokens()}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendEveningReminder()}
     */
    @Test
    @DisplayName(
            "Test sendEveningReminder(); given FCMService; then calls findAllPresentStudentTokens()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendEveningReminder()"})
    void testSendEveningReminder_givenFCMService_thenCallsFindAllPresentStudentTokens() {
        // Arrange
        when(studentRepository.findAllPresentStudentTokens()).thenReturn(new ArrayList<>());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendEveningReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(eq("EVENING_REMINDER"), isA(LocalDate.class));
        verify(studentRepository).findAllPresentStudentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified() {
        // Arrange
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(true);

        // Act
        smartFoodSchedulerService.sendReminderToUnverified();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified2() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        doThrow(new NoWhenBranchMatchedException())
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendReminderToUnverified());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Action Required"),
                        eq("You haven't verified your food status for tomorrow. Please confirm now."),
                        isA(Map.class));
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified3() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenThrow(new NoWhenBranchMatchedException());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendReminderToUnverified());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified4() {
        // Arrange
        when(studentRepository.findUnverifiedPresentTokens())
                .thenThrow(new NoWhenBranchMatchedException());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendReminderToUnverified());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified5() {
        // Arrange
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendReminderToUnverified());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified6() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);

        NotificationLogRepository notificationLogRepository = mock(NotificationLogRepository.class);
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), null);

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        notificationLogRepository);

        // Act
        smartFoodSchedulerService.sendReminderToUnverified();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <ul>
     *   <li>Given {@link ArrayList#ArrayList()} add empty string.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified(); given ArrayList() add empty string")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified_givenArrayListAddEmptyString() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add("");
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendReminderToUnverified();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <ul>
     *   <li>Given {@link FCMService}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName("Test sendReminderToUnverified(); given FCMService")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified_givenFCMService() {
        // Arrange
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(new ArrayList<>());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendReminderToUnverified();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <ul>
     *   <li>Given {@link FCMService} {@link FCMService#sendMulticastNotification(List, String,
     *       String, Map)} does nothing.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName(
            "Test sendReminderToUnverified(); given FCMService sendMulticastNotification(List, String, String, Map) does nothing")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified_givenFCMServiceSendMulticastNotificationDoesNothing() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        doNothing()
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendReminderToUnverified();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Action Required"),
                        eq("You haven't verified your food status for tomorrow. Please confirm now."),
                        isA(Map.class));
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendReminderToUnverified()}.
     *
     * <ul>
     *   <li>Given {@link FCMService#FCMService(UserRepository, FirebaseApp)} with {@link
     *       UserRepository} and {@link FirebaseApp}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendReminderToUnverified()}
     */
    @Test
    @DisplayName(
            "Test sendReminderToUnverified(); given FCMService(UserRepository, FirebaseApp) with UserRepository and FirebaseApp")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendReminderToUnverified()"})
    void testSendReminderToUnverified_givenFCMServiceWithUserRepositoryAndFirebaseApp() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);

        NotificationLogRepository notificationLogRepository = mock(NotificationLogRepository.class);
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), mock(FirebaseApp.class));

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        notificationLogRepository);

        // Act
        smartFoodSchedulerService.sendReminderToUnverified();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_1000"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName("Test sendUnverifiedReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder() {
        // Arrange
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(true);

        // Act
        smartFoodSchedulerService.sendUnverifiedReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName("Test sendUnverifiedReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder2() {
        // Arrange
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendUnverifiedReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName("Test sendUnverifiedReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder3() {
        // Arrange
        when(studentRepository.findUnverifiedPresentTokens())
                .thenThrow(new NoWhenBranchMatchedException());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendUnverifiedReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName("Test sendUnverifiedReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder4() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        doThrow(new NoWhenBranchMatchedException())
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendUnverifiedReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Action Required"),
                        eq("You haven't verified your food status for tomorrow. Please confirm now."),
                        isA(Map.class));
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName("Test sendUnverifiedReminder()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder5() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenThrow(new NoWhenBranchMatchedException());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class,
                () -> smartFoodSchedulerService.sendUnverifiedReminder());
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <ul>
     *   <li>Given {@link ArrayList#ArrayList()} add empty string.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName("Test sendUnverifiedReminder(); given ArrayList() add empty string")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder_givenArrayListAddEmptyString() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add("");
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendUnverifiedReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService} {@link FCMService#sendMulticastNotification(List, String,
     *       String, Map)} does nothing.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName(
            "Test sendUnverifiedReminder(); given FCMService sendMulticastNotification(List, String, String, Map) does nothing")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder_givenFCMServiceSendMulticastNotificationDoesNothing() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);
        doNothing()
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendUnverifiedReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Action Required"),
                        eq("You haven't verified your food status for tomorrow. Please confirm now."),
                        isA(Map.class));
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService#FCMService(UserRepository, FirebaseApp)} with {@link
     *       UserRepository} and {@link FirebaseApp}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName(
            "Test sendUnverifiedReminder(); given FCMService(UserRepository, FirebaseApp) with UserRepository and FirebaseApp")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder_givenFCMServiceWithUserRepositoryAndFirebaseApp() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);

        NotificationLogRepository notificationLogRepository = mock(NotificationLogRepository.class);
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), mock(FirebaseApp.class));

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        notificationLogRepository);

        // Act
        smartFoodSchedulerService.sendUnverifiedReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService#FCMService(UserRepository, FirebaseApp)} with {@link
     *       UserRepository} and firebaseApp is {@code null}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName(
            "Test sendUnverifiedReminder(); given FCMService(UserRepository, FirebaseApp) with UserRepository and firebaseApp is 'null'")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder_givenFCMServiceWithUserRepositoryAndFirebaseAppIsNull() {
        // Arrange
        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(stringList);

        NotificationLogRepository notificationLogRepository = mock(NotificationLogRepository.class);
        NotificationLogEntity notificationLogEntity =
                new NotificationLogEntity(
                        1L,
                        "Notification Type",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(1970, 1, 1).atStartOfDay());
        when(notificationLogRepository.save(Mockito.<NotificationLogEntity>any()))
                .thenReturn(notificationLogEntity);
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), null);

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        notificationLogRepository);

        // Act
        smartFoodSchedulerService.sendUnverifiedReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
        verify(notificationLogRepository).save(isA(NotificationLogEntity.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#sendUnverifiedReminder()}.
     *
     * <ul>
     *   <li>Given {@link FCMService}.
     *   <li>Then calls {@link StudentRepository#findUnverifiedPresentTokens()}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#sendUnverifiedReminder()}
     */
    @Test
    @DisplayName(
            "Test sendUnverifiedReminder(); given FCMService; then calls findUnverifiedPresentTokens()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.sendUnverifiedReminder()"})
    void testSendUnverifiedReminder_givenFCMService_thenCallsFindUnverifiedPresentTokens() {
        // Arrange
        when(studentRepository.findUnverifiedPresentTokens()).thenReturn(new ArrayList<>());
        when(notificationLogRepository.existsByNotificationTypeAndReferenceDate(
                Mockito.<String>any(), Mockito.<LocalDate>any()))
                .thenReturn(false);

        // Act
        smartFoodSchedulerService.sendUnverifiedReminder();

        // Assert
        verify(notificationLogRepository)
                .existsByNotificationTypeAndReferenceDate(
                        eq("UNVERIFIED_REMINDER_0900"), isA(LocalDate.class));
        verify(studentRepository).findUnverifiedPresentTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName("Test takeSnapshot()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot() {
        // Arrange
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findAllAdminTokens()).thenReturn(stringList);
        doThrow(new NoWhenBranchMatchedException())
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.takeSnapshot());
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
        verify(studentRepository).findAllAdminTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Snapshot Failed"),
                        eq("Food count snapshot job failed. Kitchen may not have accurate counts."),
                        isA(Map.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName("Test takeSnapshot()")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot2() {
        // Arrange
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());
        when(studentRepository.findAllAdminTokens()).thenThrow(new NoWhenBranchMatchedException());

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.takeSnapshot());
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
        verify(studentRepository).findAllAdminTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <ul>
     *   <li>Given {@link ArrayList#ArrayList()} add empty string.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName("Test takeSnapshot(); given ArrayList() add empty string")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot_givenArrayListAddEmptyString() {
        // Arrange
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        ArrayList<String> stringList = new ArrayList<>();
        stringList.add("");
        when(studentRepository.findAllAdminTokens()).thenReturn(stringList);

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.takeSnapshot());
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
        verify(studentRepository).findAllAdminTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <ul>
     *   <li>Given {@link DailyMessStatsRepository} {@link
     *       DailyMessStatsRepository#existsByDate(LocalDate)} return {@code true}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName(
            "Test takeSnapshot(); given DailyMessStatsRepository existsByDate(LocalDate) return 'true'")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot_givenDailyMessStatsRepositoryExistsByDateReturnTrue() {
        // Arrange
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any())).thenReturn(true);

        // Act
        smartFoodSchedulerService.takeSnapshot();

        // Assert
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <ul>
     *   <li>Given {@link FCMService} {@link FCMService#sendMulticastNotification(List, String,
     *       String, Map)} does nothing.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName(
            "Test takeSnapshot(); given FCMService sendMulticastNotification(List, String, String, Map) does nothing")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot_givenFCMServiceSendMulticastNotificationDoesNothing() {
        // Arrange
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));
        when(studentRepository.findAllAdminTokens()).thenReturn(stringList);
        doNothing()
                .when(fCMService)
                .sendMulticastNotification(
                        Mockito.<List<String>>any(),
                        Mockito.<String>any(),
                        Mockito.<String>any(),
                        Mockito.<Map<String, String>>any());

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.takeSnapshot());
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
        verify(studentRepository).findAllAdminTokens();
        verify(fCMService)
                .sendMulticastNotification(
                        isA(List.class),
                        eq("Snapshot Failed"),
                        eq("Food count snapshot job failed. Kitchen may not have accurate counts."),
                        isA(Map.class));
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <ul>
     *   <li>Given {@link FCMService#FCMService(UserRepository, FirebaseApp)} with {@link
     *       UserRepository} and {@link FirebaseApp}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName(
            "Test takeSnapshot(); given FCMService(UserRepository, FirebaseApp) with UserRepository and FirebaseApp")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot_givenFCMServiceWithUserRepositoryAndFirebaseApp() {
        // Arrange
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findAllAdminTokens()).thenReturn(stringList);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), mock(FirebaseApp.class));

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        mock(NotificationLogRepository.class));

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.takeSnapshot());
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
        verify(studentRepository).findAllAdminTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <ul>
     *   <li>Given {@link FCMService#FCMService(UserRepository, FirebaseApp)} with {@link
     *       UserRepository} and firebaseApp is {@code null}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName(
            "Test takeSnapshot(); given FCMService(UserRepository, FirebaseApp) with UserRepository and firebaseApp is 'null'")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot_givenFCMServiceWithUserRepositoryAndFirebaseAppIsNull() {
        // Arrange
        DailyMessStatsRepository dailyMessStatsRepository = mock(DailyMessStatsRepository.class);
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());

        ArrayList<String> stringList = new ArrayList<>();
        stringList.add(System.getProperty("user.timezone"));

        StudentRepository studentRepository = mock(StudentRepository.class);
        when(studentRepository.findAllAdminTokens()).thenReturn(stringList);
        StudentDailyStatusRepository studentDailyStatusRepository =
                mock(StudentDailyStatusRepository.class);
        FCMService fcmService = new FCMService(mock(UserRepository.class), null);

        SmartFoodSchedulerService smartFoodSchedulerService =
                new SmartFoodSchedulerService(
                        studentDailyStatusRepository,
                        dailyMessStatsRepository,
                        studentRepository,
                        fcmService,
                        mock(NotificationLogRepository.class));

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.takeSnapshot());
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
        verify(studentRepository).findAllAdminTokens();
    }

    /**
     * Test {@link SmartFoodSchedulerService#takeSnapshot()}.
     *
     * <ul>
     *   <li>Given {@link FCMService}.
     *   <li>Then throw {@link NoWhenBranchMatchedException}.
     * </ul>
     *
     * <p>Method under test: {@link SmartFoodSchedulerService#takeSnapshot()}
     */
    @Test
    @DisplayName("Test takeSnapshot(); given FCMService; then throw NoWhenBranchMatchedException")
    @Tag("ContributionFromDiffblue")
    @ManagedByDiffblue
    @MethodsUnderTest({"void SmartFoodSchedulerService.takeSnapshot()"})
    void testTakeSnapshot_givenFCMService_thenThrowNoWhenBranchMatchedException() {
        // Arrange
        when(dailyMessStatsRepository.existsByDate(Mockito.<LocalDate>any()))
                .thenThrow(new NoWhenBranchMatchedException());
        when(studentRepository.findAllAdminTokens()).thenReturn(new ArrayList<>());

        // Act and Assert
        assertThrows(
                NoWhenBranchMatchedException.class, () -> smartFoodSchedulerService.takeSnapshot());
        verify(dailyMessStatsRepository).existsByDate(isA(LocalDate.class));
        verify(studentRepository).findAllAdminTokens();
    }
}
