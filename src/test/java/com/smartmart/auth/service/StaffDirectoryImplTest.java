package com.smartmart.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.smartmart.auth.domain.Role;
import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.User;

/** Basis paths of the visibility rule, StaffDirectoryImpl.maySee (FR-AUTH-10). */
class StaffDirectoryImplTest {

    private static long nextId = 1;

    private static User user(RoleName... roles) {
        User user = new User("u" + nextId, "U", "h",
                Arrays.stream(roles).map(Role::new).collect(Collectors.toSet()));
        ReflectionTestUtils.setField(user, "id", nextId++);
        return user;
    }

    @Test
    void administratorSeesEveryone() {
        User admin = user(RoleName.ADMIN);

        assertThat(StaffDirectoryImpl.maySee(admin, user(RoleName.MANAGER))).isTrue();
        assertThat(StaffDirectoryImpl.maySee(admin, user(RoleName.CASHIER))).isTrue();
    }

    @Test
    void everyoneSeesThemselves() {
        User cashier = user(RoleName.CASHIER);

        assertThat(StaffDirectoryImpl.maySee(cashier, cashier)).isTrue();
    }

    @Test
    void managerSeesCashiersAndInventoryStaffOnly() {
        User manager = user(RoleName.MANAGER);

        assertThat(StaffDirectoryImpl.maySee(manager, user(RoleName.CASHIER))).isTrue();
        assertThat(StaffDirectoryImpl.maySee(manager, user(RoleName.INVENTORY_STAFF, RoleName.CASHIER))).isTrue();
        assertThat(StaffDirectoryImpl.maySee(manager, user(RoleName.MANAGER))).isFalse();
        assertThat(StaffDirectoryImpl.maySee(manager, user(RoleName.CASHIER, RoleName.MANAGER))).isFalse();
        assertThat(StaffDirectoryImpl.maySee(manager, user(RoleName.ADMIN))).isFalse();
    }

    @Test
    void cashierAndInventoryStaffSeeNoOneElse() {
        assertThat(StaffDirectoryImpl.maySee(user(RoleName.CASHIER), user(RoleName.CASHIER))).isFalse();
        assertThat(StaffDirectoryImpl.maySee(user(RoleName.INVENTORY_STAFF), user(RoleName.CASHIER))).isFalse();
    }
}
