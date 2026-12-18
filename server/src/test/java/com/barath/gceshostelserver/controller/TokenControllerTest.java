package com.barath.gceshostelserver.controller;

import com.barath.common.dto.ApiResponse;
import com.barath.common.dto.AvailableTokensResponse;
import com.barath.common.dto.MessageResponse;
import com.barath.common.dto.MealTime;
import com.barath.common.dto.TokenRequest;
import com.barath.common.dto.TokenStatsItem;
import com.barath.common.dto.TokenStatsResponse;
import com.barath.common.dto.UpdateTokenClosingRequest;
import com.barath.common.dto.ViewTokenRequest;
import com.barath.common.dto.ViewTokenResponse;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.gceshostelserver.data.entity.MenuTokenEntity;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity;
import com.barath.gceshostelserver.repository.MenuTokenRepository;
import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository;
import com.barath.gceshostelserver.repository.SystemSettingsRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.sse.SseEmitterManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Token workflow tests:
 * <ul>
 *   <li>WF-HAPPY-02 — book a meal token before closing</li>
 *   <li>WF-NEG-02 — booking a closed (locked / time-passed) token is rejected</li>
 *   <li>WF-ABUSE-04 — booking a halted token is rejected by the server</li>
 *   <li>WF-BOUND-07 — double-click / concurrent booking is serialized (optimistic lock retry)</li>
 *   <li>WF-BOUND-08 — empty subscriber list returns a friendly empty response</li>
 * </ul>
 */
@ContextConfiguration(classes = {TokenController.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class TokenControllerTest {

    @Autowired
    private TokenController tokenController;

    @MockitoBean private MenuTokenRepository menuTokenRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private StudentTokenHistoryRepository studentTokenHistoryRepository;
    @MockitoBean private SystemSettingsRepository systemSettingsRepository;
    @MockitoBean private SseEmitterManager sseEmitterManager;
    @MockitoBean private JdbcTemplate jdbcTemplate;

    private StudentEntity student;
    private MenuTokenEntity openToken;
    private MenuTokenEntity haltedToken;

    @BeforeEach
    void setUp() {
        student = new StudentEntity(
                "std-1", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());

        // An open lunch token with no closing deadline configured -> never locks.
        openToken = new MenuTokenEntity(11L, "Lunch", "MONDAY", MealTime.LUNCH, false, null, null);

        // Halted token -> booking rejected.
        haltedToken = new MenuTokenEntity(22L, "Dinner", "MONDAY", MealTime.DINNER, true, null, null);

        when(userRepository.findById("std-1")).thenReturn(Optional.of(student));

        when(systemSettingsRepository.findById("GLOBAL"))
                .thenReturn(Optional.of(new SystemSettingsEntity()));
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-02 — booking an available token
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-02: booking an open token succeeds and returns success")
    void bookOpenToken_addsToActiveTokens() {
        when(menuTokenRepository.findById(11L)).thenReturn(Optional.of(openToken));
        when(userRepository.findByIdForUpdate("std-1")).thenReturn(Optional.of(student));
        when(menuTokenRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(openToken));
        when(userRepository.saveAndFlush(any(StudentEntity.class))).thenReturn(student);

        ResponseEntity<MessageResponse> response = tokenController.updateToken("std-1",
                new TokenRequest("std-1", "Lunch", true, false, 11L));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertTrue(student.getActiveTokens().stream().anyMatch(t -> t.getId() == 11L),
                "token must be added to the student's active tokens");
        verify(userRepository).saveAndFlush(student);
    }

    // ─────────────────────────────────────────────
    // WF-ABUSE-04 — halted token
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-ABUSE-04: booking a halted token returns 400 'halted', no save")
    void bookHaltedToken_rejectedBadRequest() {
        when(menuTokenRepository.findById(33L)).thenReturn(Optional.of(haltedToken));

        ResponseEntity<MessageResponse> response = tokenController.updateToken("std-1",
                new TokenRequest("std-1", "Dinner", true, false, 33L));

        assertEquals(400, response.getStatusCode().value());
        assertFalse(response.getBody().getSuccess());
        assertTrue(response.getBody().getMessage().toLowerCase().contains("halted"));
        verify(userRepository, never()).findByIdForUpdate(any());
    }

    @Test
    @DisplayName("WF-STATE-05: deselecting an already booked halted token succeeds")
    void unbookHaltedToken_succeeds() {
        student.getActiveTokens().add(haltedToken);
        when(menuTokenRepository.findById(22L)).thenReturn(Optional.of(haltedToken));
        when(userRepository.findByIdForUpdate("std-1")).thenReturn(Optional.of(student));
        when(menuTokenRepository.findByIdForUpdate(22L)).thenReturn(Optional.of(haltedToken));
        when(userRepository.saveAndFlush(any(StudentEntity.class))).thenReturn(student);

        ResponseEntity<MessageResponse> response = tokenController.updateToken("std-1",
                new TokenRequest("std-1", "Dinner", false, false, 22L));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertFalse(student.getActiveTokens().stream().anyMatch(t -> t.getId() == 22L),
                "halted token must be removed from student's active tokens");
        verify(userRepository).saveAndFlush(student);
    }

    // ─────────────────────────────────────────────
    // WF-NEG-02 — booking a closed token (closing deadline passed)
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-NEG-02: token whose closing deadline has already passed is rejected")
    void bookClosedToken_rejectedBadRequest() {
        // Token's meal day == today and its closing day is also today → the computed
        // closing instant falls in the past → TokenLockUtil reports it locked.
        String today = LocalDate.now().getDayOfWeek().name();
        MenuTokenEntity closedToken = new MenuTokenEntity(
                44L, "Breakfast", today, MealTime.BREAKFAST, false,
                today, LocalTime.of(0, 0));
        when(menuTokenRepository.findById(44L)).thenReturn(Optional.of(closedToken));

        ResponseEntity<MessageResponse> response = tokenController.updateToken("std-1",
                new TokenRequest("std-1", "Breakfast", true, false, 44L));

        assertEquals(400, response.getStatusCode().value());
        assertFalse(response.getBody().getSuccess());
        assertTrue(response.getBody().getMessage().toLowerCase().contains("locked"));
        verify(userRepository, never()).findByIdForUpdate(any());
    }

    // ─────────────────────────────────────────────
    // WF-BOUND-07 — concurrent / double booking
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-BOUND-07: optimistic lock collision is retried asynchronously, one booking wins")
    void concurrentBookOptimisticLockIsRetried() {
        when(menuTokenRepository.findById(11L)).thenReturn(Optional.of(openToken));
        // First attempt throws optimistic lock, second succeeds.
        when(userRepository.findByIdForUpdate("std-1"))
                .thenThrow(new ObjectOptimisticLockingFailureException(StudentEntity.class, "std-1"))
                .thenReturn(Optional.of(student));
        when(menuTokenRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(openToken));
        when(userRepository.saveAndFlush(any(StudentEntity.class))).thenReturn(student);

        ResponseEntity<MessageResponse> response = tokenController.updateToken("std-1",
                new TokenRequest("std-1", "Lunch", true, false, 11L));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        // Exactly one active copy of the token (Set semantics prevents duplicates).
        assertEquals(1, student.getActiveTokens().stream().filter(t -> t.getId() == 11L).count());
    }

    // ─────────────────────────────────────────────
    // AUTHZ — self-edit vs editing another student
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("AUTHZ-01: non-admin editing another student's tokens is denied, no save")
    void normalStudentEditsOther_denied() {
        StudentEntity normal = new StudentEntity(
                "std-2", "Other", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("std-2")).thenReturn(Optional.of(normal));

        assertThrows(PermissionDeniedException.class, () ->
                tokenController.updateToken("std-2",
                        new TokenRequest("std-1", "Lunch", true, false, 11L)));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AUTHZ-02: HEAD_DEPT editing a student from another class is denied")
    void headDeptEditsOtherClass_denied() {
        StudentEntity headDept = new StudentEntity(
                "head-1", "Head", "hash", "CSE", 2, "MALE",
                false, "HEAD_DEPT", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        StudentEntity otherClass = new StudentEntity(
                "std-9", "Other", "hash", "ECE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("head-1")).thenReturn(Optional.of(headDept));
        when(userRepository.findById("std-9")).thenReturn(Optional.of(otherClass));

        assertThrows(PermissionDeniedException.class, () ->
                tokenController.updateToken("head-1",
                        new TokenRequest("std-9", "Lunch", true, false, 11L)));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AUTHZ-03: HEAD (Hostel Rep) editing another student's tokens is denied, office only")
    void headEditsOther_denied() {
        StudentEntity head = new StudentEntity(
                "head-1", "Head", "hash", "CSE", 2, "MALE",
                false, "HEAD", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("head-1")).thenReturn(Optional.of(head));

        assertThrows(PermissionDeniedException.class, () ->
                tokenController.updateToken("head-1",
                        new TokenRequest("std-1", "Lunch", true, false, 11L)));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AUTHZ-04: unauthenticated edit of another student's tokens is denied")
    void nullRequesterEditsOther_denied() {
        assertThrows(PermissionDeniedException.class, () ->
                tokenController.updateToken(null,
                        new TokenRequest("std-1", "Lunch", true, false, 11L)));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AUTHZ-05: STAFF_ADMIN (hostel office) correcting a student's tokens is allowed")
    void staffAdminEditsOther_allowed() {
        StaffEntity office = new StaffEntity("office-1", "Office", "hash", "STAFF_ADMIN");
        when(userRepository.findById("office-1")).thenReturn(Optional.of(office));
        when(menuTokenRepository.findById(11L)).thenReturn(Optional.of(openToken));
        when(userRepository.findByIdForUpdate("std-1")).thenReturn(Optional.of(student));
        when(menuTokenRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(openToken));
        when(userRepository.saveAndFlush(any(StudentEntity.class))).thenReturn(student);

        ResponseEntity<MessageResponse> response = tokenController.updateToken("office-1",
                new TokenRequest("std-1", "Lunch", true, false, 11L));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
    }

    @Test
    @DisplayName("AUTHZ-05b: a disabled STAFF_ADMIN cannot edit a student's tokens")
    void disabledStaffAdminEditsOther_denied() {
        StaffEntity office = new StaffEntity("office-1", "Office", "hash", "STAFF_ADMIN");
        office.setEnabled(false);
        when(userRepository.findById("office-1")).thenReturn(Optional.of(office));

        assertThrows(PermissionDeniedException.class, () ->
                tokenController.updateToken("office-1",
                        new TokenRequest("std-1", "Lunch", true, false, 11L)));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AUTHZ-06: DEV_ADMIN editing their own tokens is denied")
    void devAdminEditsSelf_denied() {
        StudentEntity devAdmin = new StudentEntity(
                "dev-1", "Dev", "hash", "CSE", 2, "MALE",
                false, "DEV_ADMIN", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("dev-1")).thenReturn(Optional.of(devAdmin));

        assertThrows(PermissionDeniedException.class, () ->
                tokenController.updateToken("dev-1",
                        new TokenRequest("dev-1", "Lunch", true, false, 11L)));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("AUTHZ-07: DEV_ADMIN editing another student's tokens is allowed")
    void devAdminEditsOther_allowed() {
        StudentEntity devAdmin = new StudentEntity(
                "dev-1", "Dev", "hash", "CSE", 2, "MALE",
                false, "DEV_ADMIN", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("dev-1")).thenReturn(Optional.of(devAdmin));
        when(menuTokenRepository.findById(11L)).thenReturn(Optional.of(openToken));
        when(userRepository.findByIdForUpdate("std-1")).thenReturn(Optional.of(student));
        when(menuTokenRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(openToken));
        when(userRepository.saveAndFlush(any(StudentEntity.class))).thenReturn(student);

        ResponseEntity<MessageResponse> response = tokenController.updateToken("dev-1",
                new TokenRequest("std-1", "Lunch", true, false, 11L));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
    }

    // ─────────────────────────────────────────────
    // WF-HAPPY-02 step 1 — weekly token list
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-HAPPY-02: getWeeklyTokens returns the day-token cards")
    void weeklyTokens_returnsAllTokens() {
        when(menuTokenRepository.findAll()).thenReturn(Collections.singletonList(openToken));

        ResponseEntity<ApiResponse<AvailableTokensResponse>> response = tokenController.getWeeklyTokens();

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals("WEEKLY", response.getBody().getData().getDate());
        assertEquals(1, response.getBody().getData().getTokens().size());
        assertEquals("Lunch", response.getBody().getData().getTokens().get(0).getName());
    }

    @Test
    @DisplayName("WF-BOUND-08: empty subscriber list returns 'No one wants' + empty data, no error")
    void getSubscribers_emptyList_friendlyMessage() {
        ViewTokenRequest req = new ViewTokenRequest(2, "CSE", "MALE", "Lunch", null, "MONDAY");
        when(userRepository.getTokenSubscribersWithDetails(eq(2), eq("CSE"), eq("MALE"), eq("MONDAY"), eq("Lunch"), anyCollection()))
                .thenReturn(Collections.emptyList());

        ResponseEntity<ViewTokenResponse> response =
                tokenController.getTokenSubscribers(req, "head-1");

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertTrue(response.getBody().getMessage().contains("No one wants Lunch"));
        assertNotNull(response.getBody().getData());
        assertTrue(response.getBody().getData().isEmpty());
    }

    @Test
    @DisplayName("Subscribers breakdown: a past date reads from studentTokenHistoryRepository")
    void getSubscribers_pastDate_usesHistory() {
        LocalDate pastDate = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(7);
        ViewTokenRequest req = new ViewTokenRequest(2, "CSE", "MALE", "Lunch", pastDate.toString(), null);
        Object[] row1 = new Object[] {"Student A", "21CSE01"};
        when(studentTokenHistoryRepository.findHistoricalTokenSubscribers(pastDate, 2, "CSE", "MALE", "Lunch"))
                .thenReturn(java.util.List.<Object[]>of(row1));

        ResponseEntity<ViewTokenResponse> response =
                tokenController.getTokenSubscribersByYearDept(req, "head-1");

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals(1, response.getBody().getData().size());
        assertEquals("Student A", response.getBody().getData().get(0).getName());
        assertEquals("21CSE01", response.getBody().getData().get(0).getRegisterNumber());

        verify(studentTokenHistoryRepository).findHistoricalTokenSubscribers(pastDate, 2, "CSE", "MALE", "Lunch");
        verify(userRepository, never()).getTokenSubscribersWithDetails(anyInt(), anyString(), anyString(), anyString(), anyString(), anyCollection());
    }

    @Test
    @DisplayName("getTokenSubscribers: a past date also reads from studentTokenHistoryRepository")
    void getTokenSubscribers_pastDate_usesHistory() {
        LocalDate pastDate = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(5);
        ViewTokenRequest req = new ViewTokenRequest(2, "CSE", "MALE", "Lunch", pastDate.toString(), null);
        Object[] row1 = new Object[] {"Student B", "21CSE02"};
        when(studentTokenHistoryRepository.findHistoricalTokenSubscribers(pastDate, 2, "CSE", "MALE", "Lunch"))
                .thenReturn(java.util.List.<Object[]>of(row1));

        ResponseEntity<ViewTokenResponse> response =
                tokenController.getTokenSubscribers(req, "head-1");

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals(1, response.getBody().getData().size());
        assertEquals("Student B", response.getBody().getData().get(0).getName());
        assertEquals("21CSE02", response.getBody().getData().get(0).getRegisterNumber());

        verify(studentTokenHistoryRepository).findHistoricalTokenSubscribers(pastDate, 2, "CSE", "MALE", "Lunch");
        verify(userRepository, never()).getTokenSubscribersWithDetails(anyInt(), anyString(), anyString(), anyString(), anyString(), anyCollection());
    }

    @Test
    @DisplayName("Subscribers: two distinct users with the exact same name are both returned with their register numbers")
    void getSubscribers_sameNameDifferentUsers_bothPreserved() {
        ViewTokenRequest req = new ViewTokenRequest(4, "CSE", "MALE", "EGG", null, "MONDAY");
        Object[] user1 = new Object[] {"BARATH B", "830123104011"};
        Object[] user2 = new Object[] {"BARATH B", "830123104012"};
        when(userRepository.getTokenSubscribersWithDetails(eq(4), eq("CSE"), eq("MALE"), eq("MONDAY"), eq("EGG"), anyCollection()))
                .thenReturn(java.util.List.<Object[]>of(user1, user2));

        ResponseEntity<ViewTokenResponse> response =
                tokenController.getTokenSubscribers(req, "head-1");

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals(2, response.getBody().getData().size());
        assertEquals("BARATH B", response.getBody().getData().get(0).getName());
        assertEquals("830123104011", response.getBody().getData().get(0).getRegisterNumber());
        assertEquals("BARATH B", response.getBody().getData().get(1).getName());
        assertEquals("830123104012", response.getBody().getData().get(1).getRegisterNumber());
    }

    @Test
    @DisplayName("Subscribers: when date and day are omitted, resolves default target day and queries live subscribers")
    void getSubscribers_omittedDateAndDay_resolvesTargetDay() {
        ViewTokenRequest req = new ViewTokenRequest(4, "CSE", "MALE", "EGG", null, null);
        Object[] user1 = new Object[] {"ARUN MUTHIAH P", "830123104008"};
        when(userRepository.getTokenSubscribersWithDetails(eq(4), eq("CSE"), eq("MALE"), anyString(), eq("EGG"), anyCollection()))
                .thenReturn(java.util.List.<Object[]>of(user1));

        ResponseEntity<ViewTokenResponse> response =
                tokenController.getTokenSubscribers(req, "head-1");

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals(1, response.getBody().getData().size());
        assertEquals("ARUN MUTHIAH P", response.getBody().getData().get(0).getName());
        assertEquals("830123104008", response.getBody().getData().get(0).getRegisterNumber());
        // Verifies day is NOT empty string
        verify(userRepository).getTokenSubscribersWithDetails(eq(4), eq("CSE"), eq("MALE"), argThat(day -> day != null && !day.isBlank()), eq("EGG"), anyCollection());
    }

    // ─────────────────────────────────────────────
    // WF-STATE-04 — token state transitions
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-STATE-04: toggle-halt(true) halts a token and bumps the token version")
    void toggleHalt_halt_enabled() {
        when(menuTokenRepository.findById(22L)).thenReturn(Optional.of(haltedToken));

        ResponseEntity<MessageResponse> response =
                tokenController.toggleHaltToken(22L, true);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        ArgumentCaptor<MenuTokenEntity> captor = ArgumentCaptor.forClass(MenuTokenEntity.class);
        verify(menuTokenRepository).save(captor.capture());
        assertTrue(captor.getValue().isHalted(), "token must be halted");
        verify(sseEmitterManager).broadcast(eq("token_version"), anyString());
    }

    @Test
    @DisplayName("WF-STATE-04: toggle-halt(false) re-enables booking on a halted token")
    void toggleHalt_unhalt_reenables() {
        MenuTokenEntity halted = new MenuTokenEntity(22L, "Dinner", "MONDAY", MealTime.DINNER, true, null, null);
        when(menuTokenRepository.findById(22L)).thenReturn(Optional.of(halted));

        tokenController.toggleHaltToken(22L, false);

        ArgumentCaptor<MenuTokenEntity> captor = ArgumentCaptor.forClass(MenuTokenEntity.class);
        verify(menuTokenRepository).save(captor.capture());
        assertFalse(captor.getValue().isHalted(), "token must be un-halted");
    }

    @Test
    @DisplayName("WF-STATE-04: a male HEAD can set a token closing time (locks booking after deadline)")
    void closingTime_maleHead_setsDeadline() {
        StudentEntity maleHead = new StudentEntity("head-m", "Head", "hash",
                "CSE", 2, "MALE", false, "HEAD", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("head-m")).thenReturn(Optional.of(maleHead));
        when(menuTokenRepository.findById(11L)).thenReturn(Optional.of(openToken));

        ResponseEntity<ApiResponse<String>> response = tokenController.updateTokenClosingTime(
                "head-m", 11L, new UpdateTokenClosingRequest("MONDAY", "18:00"));

        assertEquals(200, response.getStatusCode().value());
        verify(menuTokenRepository).save(openToken);
        verify(sseEmitterManager).broadcast(eq("token_version"), anyString());
    }

    @Test
    @DisplayName("WF-STATE-04 (neg): a non-HEAD male student cannot set closing time -> PermissionDenied")
    void closingTime_nonHead_denied() {
        StudentEntity normal = new StudentEntity("n-1", "N", "H",
                "CSE", 2, "MALE", false, "NORMAL", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("n-1")).thenReturn(Optional.of(normal));

        assertThrows(PermissionDeniedException.class,
                () -> tokenController.updateTokenClosingTime("n-1", 11L,
                        new UpdateTokenClosingRequest("MONDAY", "18:00")));
        verify(menuTokenRepository, never()).save(any());
    }

    // ─────────────────────────────────────────────
    // WF-BOUND-06 — invalid date parameter
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("WF-BOUND-06 (GAP): /tokens/available?date=garbage throws instead of returning 400")
    void availableTokens_invalidDate_notGraceful() {
        assertThrows(java.time.format.DateTimeParseException.class,
                () -> tokenController.getAvailableTokens("garbage"));
    }

    @Test
    @DisplayName("Token stats: a past date reads the archived per-day snapshot, not live subscriptions")
    void getTokenStats_pastDate_usesHistory() {
        LocalDate pastDate = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(7);

        Object[] maleRow = new Object[] {"MALE", 2, "CSE", "Chicken Biryani"};
        Object[] maleRow2 = new Object[] {"MALE", 2, "CSE", "Chicken Biryani"};
        Object[] femaleRow = new Object[] {"FEMALE", 3, "ECE", "Chicken Biryani"};
        when(studentTokenHistoryRepository.findTokenDetailsByDate(pastDate))
                .thenReturn(java.util.List.of(
                        maleRow, maleRow2, femaleRow
                ));

        ResponseEntity<ApiResponse<TokenStatsResponse>> response =
                tokenController.getTokenStats(pastDate.toString(), null);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals(pastDate.toString(), response.getBody().getData().getDate());

        verify(studentTokenHistoryRepository).findTokenDetailsByDate(pastDate);
        verify(userRepository, never()).findActiveTokenDetailsByDay(anyString());

        assertEquals(1, response.getBody().getData().getStats().size());
        TokenStatsItem item = response.getBody().getData().getStats().get(0);
        assertEquals("Chicken Biryani", item.getTokenName());
        assertEquals(3L, item.getTotalCount());
        assertEquals(2L, item.getMaleCount());
        assertEquals(1L, item.getFemaleCount());
        // 2 male CSE year-2 + 1 female ECE year-3
        assertEquals(2L, item.getYearBreakdown().get(2));
        assertEquals(1L, item.getYearBreakdown().get(3));
        assertEquals(2L, item.getClassBreakdown().get("2 CSE"));
        assertEquals(1L, item.getClassBreakdown().get("3 ECE"));
    }

    @Test
    @DisplayName("Token stats: a past date with no archived data returns empty (zero) stats")
    void getTokenStats_pastDate_noHistory_returnsEmpty() {
        LocalDate pastDate = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(3);
        when(studentTokenHistoryRepository.findTokenDetailsByDate(pastDate))
                .thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<TokenStatsResponse>> response =
                tokenController.getTokenStats(pastDate.toString(), null);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        assertEquals(pastDate.toString(), response.getBody().getData().getDate());
        assertTrue(response.getBody().getData().getStats().isEmpty());
        verify(userRepository, never()).findActiveTokenDetailsByDay(anyString());
    }

    // ─────────────────────────────────────────────
    // Default stats date — nearest day with an active (non-halted) token
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("Token stats: default date is today when today has a non-halted token")
    void getTokenStats_defaultDate_prefersToday() {
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        MenuTokenEntity todaysToken =
                new MenuTokenEntity(11L, "Lunch", today.getDayOfWeek().name(), MealTime.LUNCH, false, null, null);

        when(menuTokenRepository.findAll())
                .thenReturn(java.util.List.of(todaysToken));
        when(userRepository.findActiveTokenDetailsByDay(today.getDayOfWeek().name()))
                .thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<TokenStatsResponse>> response =
                tokenController.getTokenStats(null, null);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(today.toString(), response.getBody().getData().getDate());
        // Today is not before today -> live subscriptions, never the archive.
        verify(userRepository).findActiveTokenDetailsByDay(today.getDayOfWeek().name());
        verify(studentTokenHistoryRepository, never()).findTokenDetailsByDate(any());
    }

    @Test
    @DisplayName("Token stats: default date skips a fully-halted day and picks the next day with an active token")
    void getTokenStats_defaultDate_skipsHaltedDay() {
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        LocalDate nextActive = today.plusDays(3);
        MenuTokenEntity haltedToday =
                new MenuTokenEntity(22L, "Dinner", today.getDayOfWeek().name(), MealTime.DINNER, true, null, null);
        MenuTokenEntity openLater =
                new MenuTokenEntity(11L, "Lunch", nextActive.getDayOfWeek().name(), MealTime.LUNCH, false, null, null);

        when(menuTokenRepository.findAll())
                .thenReturn(java.util.List.of(haltedToday, openLater));
        when(userRepository.findActiveTokenDetailsByDay(nextActive.getDayOfWeek().name()))
                .thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<TokenStatsResponse>> response =
                tokenController.getTokenStats(null, null);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(nextActive.toString(), response.getBody().getData().getDate());
        verify(userRepository).findActiveTokenDetailsByDay(nextActive.getDayOfWeek().name());
        verify(studentTokenHistoryRepository, never()).findTokenDetailsByDate(any());
    }
}