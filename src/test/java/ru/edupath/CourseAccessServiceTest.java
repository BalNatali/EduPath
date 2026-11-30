package ru.edupath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.service.CourseAccessService;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Проверяю, что материалы курса открываются только при действующем доступе или профильном праве.
class CourseAccessServiceTest {

    private static final Long COURSE_ID = 5L;

    private UserRepository users;
    private UserCourseAccessRepository accessRepository;
    private CourseAccessService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        accessRepository = mock(UserCourseAccessRepository.class);
        service = new CourseAccessService(
                users,
                accessRepository,
                new AdminPermissionService(),
                mock(LessonRepository.class)
        );
    }

    @Test
    void anonymousUserGetsUnauthorized() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.requireCourseAccess(COURSE_ID, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
    }

    @Test
    void studentWithActiveAccessIsAllowed() {
        User student = user(1L, "student@example.com", UserRole.STUDENT);
        grant(student, true, today().plusDays(5));

        assertDoesNotThrow(() -> service.requireCourseAccess(COURSE_ID, login(student)));
    }

    @Test
    void studentWithoutAccessIsForbidden() {
        User student = user(1L, "student@example.com", UserRole.STUDENT);
        when(accessRepository.findByUser_IdAndCourse_Id(1L, COURSE_ID)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.requireCourseAccess(COURSE_ID, login(student))
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void studentWithExpiredOrDisabledAccessIsForbidden() {
        User expired = user(1L, "expired@example.com", UserRole.STUDENT);
        grant(expired, true, today().minusDays(1));

        User disabled = user(2L, "disabled@example.com", UserRole.STUDENT);
        grant(disabled, false, today().plusDays(5));

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(
                ResponseStatusException.class,
                () -> service.requireCourseAccess(COURSE_ID, login(expired))
        ).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(
                ResponseStatusException.class,
                () -> service.requireCourseAccess(COURSE_ID, login(disabled))
        ).getStatusCode());
    }

    @Test
    void parentCannotOpenCourseMaterials() {
        User parent = user(3L, "parent@example.com", UserRole.PARENT);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.requireCourseAccess(COURSE_ID, login(parent))
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void teacherWithLessonPermissionIsAllowedWithoutCourseAccess() {
        User teacher = user(4L, "teacher@example.com", UserRole.TEACHER);
        teacher.setAdminPermissions(Set.of(AdminPermission.MANAGE_LESSONS));

        assertDoesNotThrow(() -> service.requireCourseAccess(COURSE_ID, login(teacher)));
    }

    @Test
    void teacherWithoutPermissionNeedsOwnCourseAccess() {
        User teacher = user(4L, "teacher@example.com", UserRole.TEACHER);
        when(accessRepository.findByUser_IdAndCourse_Id(4L, COURSE_ID)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.requireCourseAccess(COURSE_ID, login(teacher))
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    // Создаю пользователя и регистрирую его в заглушке репозитория.
    private User user(Long id, String email, UserRole role) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail(email);
        user.setRole(role);
        when(users.findByEmailIgnoreCase(email)).thenReturn(Optional.of(user));
        return user;
    }

    // Назначаю ученику доступ к курсу с нужным состоянием.
    private void grant(User user, boolean enabled, LocalDate until) {
        UserCourseAccess access = new UserCourseAccess();
        access.setUser(user);
        access.setEnabled(enabled);
        access.setAccessUntil(until);
        when(accessRepository.findByUser_IdAndCourse_Id(user.getId(), COURSE_ID))
                .thenReturn(Optional.of(access));
    }

    private Authentication login(User user) {
        return new UsernamePasswordAuthenticationToken(user.getEmail(), null);
    }

    private LocalDate today() {
        return LocalDate.now(ZoneId.of("Europe/Moscow"));
    }
}
