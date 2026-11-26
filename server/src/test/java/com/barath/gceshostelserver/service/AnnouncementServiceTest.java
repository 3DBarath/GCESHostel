package com.barath.gceshostelserver.service;

import com.barath.common.data.AnnouncementLevel;
import com.barath.common.dto.AnnouncementRequest;
import com.barath.common.dto.TargetFilters;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.gceshostelserver.data.entity.AnnouncementEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.repository.AnnouncementRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.util.AfterCommitExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Announcement workflows:
 * <ul>
 *   <li>WF-HAPPY-07 — HEAD_DEPT posts an ALL announcement to its own class</li>
 *   <li>WF-NEG-08 — HEAD_DEPT cannot send level FULL (sendAccessControl = ALL)</li>
 *   <li>WF-ABUSE-01 — sender-filters scope is NOT validated on FULL (documents the gap)</li>
 * </ul>
 */
@ContextConfiguration(classes = {AnnouncementService.class})
@ExtendWith(SpringExtension.class)
@Tag("service")
class AnnouncementServiceTest {

    @Autowired private AnnouncementService announcementService;

    @MockitoBean private AnnouncementRepository announcementRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private AfterCommitExecutor afterCommitExecutor;

    private StudentEntity headDept; // CSE, 2nd, Male -> sendAccessControl = ALL

    @BeforeEach
    void setUp() {
        headDept = new StudentEntity("head-1", "Dept Rep", "hash",
                "CSE", 2, "MALE", false, "HEAD_DEPT", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(announcementRepository.save(any(AnnouncementEntity.class)))
                .then(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("WF-HAPPY-07: HEAD_DEPT posting an ALL-level announcement succeeds")
    void headDeptSendAll_succeeds() {
        when(userRepository.findById("head-1")).thenReturn(Optional.of(headDept));

        String result = announcementService.sendAnnouncement("head-1", new AnnouncementRequest(
                "head-1", "Title", "Message body", AnnouncementLevel.ALL,
                new TargetFilters("CSE", "2", "MALE", null)));

        assertEquals("Announcement Sent Successfully", result);
        verify(announcementRepository).save(any(AnnouncementEntity.class));
    }

    @Test
    @DisplayName("WF-NEG-08: an ALL-access sender (NORMAL admin) is denied level FULL")
    void normalSenderFull_denied() {
        // NORMAL admin can send = true, sendAccessControl = ALL. The guard at
        // AnnouncementService only permits level == ALL, so FULL is rejected.
        StudentEntity normal = new StudentEntity("head-1", "Class Rep", "hash",
                "CSE", 2, "MALE", false, "NORMAL", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("head-1")).thenReturn(Optional.of(normal));

        assertThrows(PermissionDeniedException.class, () -> announcementService.sendAnnouncement(
                "head-1",
                new AnnouncementRequest("head-1", "t", "m", AnnouncementLevel.FULL,
                        new TargetFilters("CSE", "2", "MALE", null))));
        verify(announcementRepository, never()).save(any());
    }

    @Test
    @DisplayName("WF-ABUSE-01 (GAP): sender with FULL-level access can target another class - filters not validated")
    void headSendToOtherDept_isNotScoped() {
        // A HEAD (FULL access) may legitimately send FULL; the service does not
        // cryptographically bind targetFilters to the sender's own class.
        StudentEntity head = new StudentEntity("head-2", "Hostel Rep", "hash",
                "CSE", 2, "MALE", false, "HEAD", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("head-2")).thenReturn(Optional.of(head));

        // Attempt to reach ECE students by spoofing the dept filter.
        String result = announcementService.sendAnnouncement("head-2", new AnnouncementRequest(
                "head-2", "t", "m", AnnouncementLevel.FULL,
                new TargetFilters("ECE", "2", "MALE", null)));

        // Actual behaviour: the spoofed filters are persisted unvalidated.
        assertEquals("Announcement Sent Successfully", result);
    }
}