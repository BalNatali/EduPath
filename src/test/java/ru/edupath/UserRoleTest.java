package ru.edupath;

import org.junit.jupiter.api.Test;
import ru.edupath.entity.UserRole;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserRoleTest {

    @Test
    void onlyStudentsAreLearners() {
        assertTrue(UserRole.STUDENT.isLearner());
        assertTrue(UserRole.ADULT_STUDENT.isLearner());

        assertFalse(UserRole.PARENT.isLearner());
        assertFalse(UserRole.TEACHER.isLearner());
        assertFalse(UserRole.MANAGER.isLearner());
        assertFalse(UserRole.LEADERSHIP.isLearner());
        assertFalse(UserRole.ADMIN.isLearner());
    }

    @Test
    void staffAndAdministratorHaveOwnLearnerCabinet() {
        assertTrue(UserRole.STUDENT.canAccessLearnerCabinet());
        assertTrue(UserRole.ADULT_STUDENT.canAccessLearnerCabinet());
        assertTrue(UserRole.TEACHER.canAccessLearnerCabinet());
        assertTrue(UserRole.MANAGER.canAccessLearnerCabinet());
        assertTrue(UserRole.LEADERSHIP.canAccessLearnerCabinet());
        assertTrue(UserRole.ADMIN.canAccessLearnerCabinet());
    }

    @Test
    void parentUsesSeparateCabinet() {
        assertFalse(UserRole.PARENT.canAccessLearnerCabinet());
    }
}
