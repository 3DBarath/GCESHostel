package com.barath.gceshostelserver.service;

import com.barath.common.dto.DisableOption;
import com.barath.common.dto.ToggleUserStatusResponse;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.gceshostelserver.data.entity.AdminAuditLog;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.repository.AdminAuditLogRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * WF-STATE-02 — Account lifecycle: created → disabled → re-enabled.
 *
 * <p>The service runs its body inside a real {@link TransactionTemplate}; in tests the
 * template is mocked to execute the transaction callback inline.
 */
@ContextConfiguration(classes = {UserDisableService.class})
@ExtendWith(SpringExtension.class)
@Tag("service")
class UserDisableServiceTest {

    @Autowired private UserDisableService userDisableService;

    @MockitoBean private UserRepository userRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private AdminAuditLogRepository auditLogRepository;
    @MockitoBean private TransactionTemplate transactionTemplate;

    private void runTransactionCallbackLikeSpring() {
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> callback = inv.getArgument(0);
            return callback.doInTransaction(
                    org.mockito.Mockito.mock(org.springframework.transaction.TransactionStatus.class));
        });
    }

    @Test
    @DisplayName("WF-STATE-02: STAFF_ADMIN disables a student -> isEnabled=false, audit USER_DISABLED")
    void disableStudent_setsIsEnabledFalse() {
        runTransactionCallbackLikeSpring();
        StaffEntity admin = new StaffEntity("admin-1", "Admin", "hash", "STAFF_ADMIN", null, null, null);
        StudentEntity target = new StudentEntity("s-1", "Student", "hash", "CSE", 2, "MALE",
                true, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("admin-1")).thenReturn(Optional.of(admin));
        when(userRepository.findById("s-1")).thenReturn(Optional.of(target));
        when(userRepository.save(any())).thenReturn(target);

        ToggleUserStatusResponse resp = userDisableService.toggleUserEnabled(
                "admin-1", "s-1", false, DisableOption.UNTIL_CHANGED, null, "Hostel closure");

        assertTrue(resp.getSuccess());
        assertFalse(target.isEnabled(), "student must be disabled");
        assertEquals("Hostel closure", target.getDisableReason());
        verify(auditLogRepository).save(any(AdminAuditLog.class));
    }

    @Test
    @DisplayName("WF-STATE-02: STAFF_ADMIN re-enables the student -> isEnabled=true again")
    void reEnable_setsIsEnabledTrue() {
        runTransactionCallbackLikeSpring();
        StaffEntity admin = new StaffEntity("admin-1", "Admin", "hash", "STAFF_ADMIN", null, null, null);
        StudentEntity target = new StudentEntity("s-1", "Student", "hash", "CSE", 2, "MALE",
                false, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("admin-1")).thenReturn(Optional.of(admin));
        when(userRepository.findById("s-1")).thenReturn(Optional.of(target));
        when(userRepository.save(any())).thenReturn(target);

        ToggleUserStatusResponse resp = userDisableService.toggleUserEnabled(
                "admin-1", "s-1", true, null, null, null);

        assertTrue(resp.getSuccess());
        assertTrue(target.isEnabled(), "must be re-enabled");
        verify(auditLogRepository).save(any(AdminAuditLog.class));
    }

    @Test
    @DisplayName("WF-STATE-02 (neg): STAFF_WARDEN cannot disable users")
    void warden_disable_denied() {
        runTransactionCallbackLikeSpring();
        StaffEntity warden = new StaffEntity("warden-1", "Warden", "hash", "STAFF_WARDEN", "MALE", null, null);
        StudentEntity target = new StudentEntity("s-1", "Student", "hash", "CSE", 2, "MALE",
                true, "NONE", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("warden-1")).thenReturn(Optional.of(warden));
        when(userRepository.findById("s-1")).thenReturn(Optional.of(target));

        assertThrows(PermissionDeniedException.class,
                () -> userDisableService.toggleUserEnabled("warden-1", "s-1", false, DisableOption.UNTIL_CHANGED, null, null));
        verify(auditLogRepository, never()).save(any());
    }
}