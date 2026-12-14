package com.barath.gceshostelserver.controller;

import com.barath.common.dto.*;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.gceshostelserver.repository.SystemSettingsRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Admin workflow controller tests:
 * <ul>
 *   <li>WF-HAPPY-04 — add a single student</li>
 *   <li>WF-ABUSE-07 — transfer-admin-access permission enforcement surfaces</li>
 *   <li>WF-HAPPY-09 — transfer admin access (DEV_ADMIN)</li>
 *   <li>WF-STATE-05 — promote-cascade</li>
 * </ul>
 *
 * <p>Permission enforcement itself lives in the services (covered by
 * StudentManagementServiceTest and the role services), so here we assert the
 * controller correctly wires request DTO fields into the services and
 * forwards the result.</p>
 */
@ContextConfiguration(classes = {AdminController.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class AdminControllerTest {

    @Autowired private AdminController adminController;

    @MockitoBean private StudentManagementService studentManagementService;
    @MockitoBean private StaffManagementService staffManagementService;
    @MockitoBean private StudentDetailService studentDetailService;
    @MockitoBean private PromotionService promotionService;
    @MockitoBean private ProfileService profileService;
    @MockitoBean private RoleManagementService roleManagementService;
    @MockitoBean private AuditLogService auditLogService;
    @MockitoBean private UserDisableService userDisableService;
    @MockitoBean private com.barath.gceshostelserver.service.ResponsibilityGapService responsibilityGapService;
    @MockitoBean private SystemSettingsRepository systemSettingsRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private UserRepository userRepository;

    @Test
    @DisplayName("WF-HAPPY-04: STAFF_ADMIN adds a single student (delegated to service)")
    void addSingleStudent_delegates() {
        when(studentManagementService.addSingleStudent("admin-1", "830123104001", "CSE", 2, "MALE", null))
                .thenReturn("Student 830123104001 added successfully");

        ResponseEntity<ApiResponse<String>> response = adminController.addSingleStudent("admin-1",
                new AddSingleStudentRequest("830123104001", null, "CSE", 2, "MALE"));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().getSuccess());
        // (@SerialName("id") means the DTO serializes as "id", but the Java field stays regnos)
        verify(studentManagementService).addSingleStudent("admin-1", "830123104001", "CSE", 2, "MALE", null);
    }

    @Test
    @DisplayName("WF-ABUSE-07: non-DEV_ADMIN transfer is rejected by the role service")
    void transferAdminAccess_notAllowed_denied() {
        doThrow(new PermissionDeniedException("Only DEV_ADMIN can transfer access"))
                .when(roleManagementService).transferAdminAccess("head-2", "target-1", "confirm-code");

        assertThrows(PermissionDeniedException.class, () -> adminController.transferAdminAccess("head-2",
                new TransferAdminAccessRequest("head-2", "target-1", "confirm-code")));
    }

    @Test
    @DisplayName("WF-HAPPY-09: DEV_ADMIN transfer admin access (delegates)")
    void transferAdminAccess_devAdmin_delegates() {
        when(roleManagementService.transferAdminAccess("dev-1", "target-1", "confirm")).
                thenReturn("Admin access transferred");

        ResponseEntity<ApiResponse<String>> response = adminController.transferAdminAccess("dev-1",
                new TransferAdminAccessRequest("dev-1", "target-1", "confirm"));

        assertEquals(200, response.getStatusCode().value());
        assertEquals("Admin access transferred", response.getBody().getData());
    }

    @Test
    @DisplayName("WF-STATE-05: promote-cascade delegates to promotion service")
    void promoteCascade_delegates() {
        when(promotionService.cascadePromotion("dev-1", "CSE", "CONFIRM", "2027-28", "2027-05-31", null)).thenReturn("Promotion done");

        ResponseEntity<ApiResponse<String>> response = adminController.promoteCascade("dev-1",
                new CascadePromoteRequest("dev-1", "CSE", "CONFIRM", "2027-28", "2027-05-31", null));

        assertEquals(200, response.getStatusCode().value());
        verify(promotionService).cascadePromotion("dev-1", "CSE", "CONFIRM", "2027-28", "2027-05-31", null);
    }
}