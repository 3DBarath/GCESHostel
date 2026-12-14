package com.barath.gceshostelserver.mapper;

import com.barath.common.data.Staff;
import com.barath.common.data.StaffRole;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.mapper.UserMapperKt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserMapperTest {

    private static StaffRole viewOf(String role) {
        return ((Staff) UserMapperKt.toDomain(new StaffEntity("s1", "S", "hash", role))).getRole();
    }

    @Test
    @DisplayName("Staff accounts are shown with their own role; unknown roles get the least access")
    void staffRoles() {
        assertEquals(StaffRole.STAFF_ADMIN, viewOf("STAFF_ADMIN"));
        assertEquals(StaffRole.STAFF_WARDEN, viewOf("STAFF_WARDEN"));
        assertEquals(StaffRole.STAFF_ELECTRICIAN, viewOf("STAFF_ELECTRITION"));
        assertEquals(StaffRole.STAFF_NORMAL, viewOf("STAFF_NORMAL"));
        assertEquals(StaffRole.STAFF_NORMAL, viewOf("SOMETHING_ELSE"));
    }

    @Test
    @DisplayName("The developer administrator's staff account is shown the office screens")
    void devAdminStaffAccount() {
        assertEquals(StaffRole.STAFF_ADMIN, viewOf("DEV_ADMIN"));
    }
}
