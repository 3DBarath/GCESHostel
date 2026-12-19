package com.barath.gceshostelserver.service;

import com.barath.common.dto.UpdateStaffRequest;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.data.entity.AdminAuditLog;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.repository.AdminAuditLogRepository;
import com.barath.gceshostelserver.repository.RefreshTokenRepository;
import com.barath.gceshostelserver.repository.SessionRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffManagementServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private StaffAppAccessService staffAppAccessService;
    @Mock private SessionRepository sessionRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private JwtAuthenticationFilter jwtAuthenticationFilter;
    @Mock private AdminAuditLogRepository auditLogRepository;

    private StaffManagementService service;
    private StaffEntity target;

    @BeforeEach
    void setUp() {
        service = new StaffManagementService(userRepository, passwordEncoder, staffAppAccessService,
                sessionRepository, refreshTokenRepository, jwtAuthenticationFilter, auditLogRepository);
        StaffEntity admin = new StaffEntity("OF02", "Office Clerk", "hash", "STAFF_ADMIN", null, null, null);
        target = new StaffEntity("WD01", "Warden One", "hash", "STAFF_NORMAL", null, null, null);
        when(userRepository.findById("OF02")).thenReturn(Optional.of(admin));
        when(userRepository.findById("WD01")).thenReturn(Optional.of(target));
    }

    @Test
    void roleChangeIsAuditedWithTheActingAdminAndTakesEffectImmediately() {
        service.updateStaff("OF02", new UpdateStaffRequest("WD01", "STAFF_WARDEN", null, null, null));

        ArgumentCaptor<AdminAuditLog> audit = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogRepository).save(audit.capture());
        assertEquals("OF02", audit.getValue().getActorId());
        assertEquals("WD01", audit.getValue().getTargetId());
        assertEquals("ROLE_CHANGE", audit.getValue().getActionType());
        assertEquals("STAFF_NORMAL", audit.getValue().getPreviousValue());
        assertEquals("STAFF_WARDEN", audit.getValue().getNewValue());
        verify(jwtAuthenticationFilter).invalidateUserRoleCache("WD01");
    }

    @Test
    void editWithoutRoleChangeWritesNoRoleAudit() {
        service.updateStaff("OF02", new UpdateStaffRequest("WD01", "STAFF_NORMAL", null, "ECE", null));

        verify(auditLogRepository, never()).save(any());
        verify(jwtAuthenticationFilter, never()).invalidateUserRoleCache(any());
        assertEquals("ECE", target.getDepartment());
    }

    @Test
    void updateStaffNormalizesGenderAndRejectsInvalidValues() {
        service.updateStaff("OF02", new UpdateStaffRequest("WD01", null, " female ", null, null));
        assertEquals("FEMALE", target.getGender());

        assertThrows(ValidationException.class, () ->
                service.updateStaff("OF02", new UpdateStaffRequest("WD01", null, "OTHER", null, null)));
    }
}
