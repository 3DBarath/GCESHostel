package com.barath.gceshostelserver.controller;

import com.barath.common.dto.ApiResponse;
import com.barath.common.dto.MealTime;
import com.barath.common.dto.MenuResponse;
import com.barath.common.dto.WeeklyMenuDto;
import com.barath.common.dto.WeeklyMenuUpdateRequest;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity;
import com.barath.gceshostelserver.repository.SystemSettingsRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.service.MenuService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Menu workflows:
 * <ul>
 *   <li>WF-ALT-05 — STAFF_MESS views the menu for a specific date via GET /menu/{date}</li>
 *   <li>WF-NEG-10 / WF-ABUSE-11 — Female HEAD is denied menu editing (asymmetric rule)</li>
 *   <li>WF-BOUND-06 — invalid date parameter is not handled gracefully today (gap)</li>
 * </ul>
 */
@ContextConfiguration(classes = {MenuController.class})
@ExtendWith(SpringExtension.class)
@Tag("controller")
class MenuControllerTest {

    @Autowired private MenuController menuController;

    @MockitoBean private MenuService menuService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private SystemSettingsRepository systemSettingsRepository;

    @BeforeEach
    void setUp() {
        when(systemSettingsRepository.findById("GLOBAL"))
                .thenReturn(Optional.of(new SystemSettingsEntity()));
    }

    private StudentEntity student(String id, String gender, String adminLevel) {
        return new StudentEntity(id, "Student", "hash",
                "CSE", 2, gender, false, adminLevel, true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
    }

    @Test
    @DisplayName("WF-ALT-05: menu for a specific date resolves the day's meals")
    void menuForDate_returnsMenus() {
        MenuResponse lunch = new MenuResponse("LUNCH_2026-08-10", "2026-08-10",
                MealTime.LUNCH, List.of("Curd Rice"), Collections.emptyList());
        when(menuService.getMenuForDate(any(java.time.LocalDate.class)))
                .thenReturn(List.of(lunch));

        ResponseEntity<ApiResponse<List<MenuResponse>>> response =
                menuController.getMenuForDate("2026-08-10");

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().getSuccess());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("WF-NEG-10 / WF-ABUSE-11: a female HEAD is denied menu editing (menuPermission.canEdit == false)")
    void femaleHead_editMenu_denied() {
        StudentEntity femaleHead = student("fh-1", "FEMALE", "HEAD");
        when(userRepository.findById("fh-1")).thenReturn(Optional.of(femaleHead));

        WeeklyMenuUpdateRequest req = new WeeklyMenuUpdateRequest("fh-1", List.of(
                new WeeklyMenuDto("LUNCH", "A", "B", "C", "D", "E", "F", "G", Collections.emptyList())));

        PermissionDeniedException ex = assertThrows(PermissionDeniedException.class,
                () -> menuController.updateWeeklyMenu("fh-1", req));

        assertTrue(ex.getMessage().contains("edit the menu"));
        verify(menuService, never()).updateWeeklyMenu(any());
    }

    @Test
    @DisplayName("WF-NEG-10 (positive control): a male HEAD can edit the menu")
    void maleHead_editMenu_denied() {
        StudentEntity maleHead = student("mh-1", "MALE", "HEAD");
        when(userRepository.findById("mh-1")).thenReturn(Optional.of(maleHead));
        when(menuService.updateWeeklyMenu(any())).thenReturn("Menu Updated Successfully");

        WeeklyMenuUpdateRequest req = new WeeklyMenuUpdateRequest("mh-1", Collections.emptyList());

        ResponseEntity<ApiResponse<String>> response = menuController.updateWeeklyMenu("mh-1", req);

        assertEquals(200, response.getStatusCode().value());
        verify(menuService).updateWeeklyMenu(eq(req));
    }

    @Test
    @DisplayName("WF-BOUND-06 (GAP): invalid date '32-13-2025' throws, not a graceful 400")
    void menuForDate_invalidDate_notGraceful() {
        assertThrows(DateTimeParseException.class,
                () -> menuController.getMenuForDate("32-13-2025"));
        verify(menuService, never()).getMenuForDate(any());
    }
}