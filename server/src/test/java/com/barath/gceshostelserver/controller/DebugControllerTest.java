package com.barath.gceshostelserver.controller;

import com.barath.common.dto.ApiResponse;
import com.barath.gceshostelserver.service.SmartFoodSchedulerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

/**
 * Developer console / heartbeat workflows:
 * <ul>
 *   <li>WF-HAPPY-10 — system heartbeat (alive) + manual snapshot trigger</li>
 * </ul>
 */
@ContextConfiguration(classes = {DebugController.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class DebugControllerTest {

    @Autowired
    private DebugController debugController;

    @MockitoBean
    private SmartFoodSchedulerService schedulerService;

    @Test
    @DisplayName("WF-HAPPY-10: /api/debug/alive reports the server is reachable")
    void alive_returnsUpIndicator() {
        String body = debugController.alive();
        assertFalse(body.isBlank());
        assertTrue(body.toLowerCase().contains("alive"));
    }

    @Test
    @DisplayName("WF-HAPPY-10: manual snapshot trigger delegates to scheduler and reports success")
    void triggerSnapshot_runsJob() {
        ApiResponse<String> response = debugController.triggerSnapshot();

        assertTrue(response.getSuccess());
        assertEquals("System snapshot taken", response.getMessage());
        verify(schedulerService).takeSnapshot();
    }

    @Test
    @DisplayName("WF-HAPPY-10: version endpoint exposes app version")
    void version_returnsValue() {
        ApiResponse<String> response = debugController.getVersion();
        assertTrue(response.getSuccess());
        assertNotNull(response.getData());
    }
}