package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.Assignment;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.User;
import ru.edupath.exception.LessonNotFoundException;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

// Проверяю, что пользователь имеет право открывать учебные материалы выбранного курса.
@Service
public class CourseAccessService {

    private static final ZoneId MOSCOW_ZONE = ZoneId.of("Europe/Moscow");

    private final UserRepository userRepository;
    private final UserCourseAccessRepository accessRepository;
    private final AdminPermissionService permissionService;
    private final LessonRepository lessonRepository;

    public CourseAccessService(
            UserRepository userRepository,
            UserCourseAccessRepository accessRepository,
            AdminPermissionService permissionService,
            LessonRepository lessonRepository
    ) {
        this.userRepository = userRepository;
        this.accessRepository = accessRepository;
        this.permissionService = permissionService;
        this.lessonRepository = lessonRepository;
    }

    // Проверяю доступ к курсу: сотрудники с профильными правами видят курсы для работы,
    // а учебный кабинет открывает курс только при действующем доступе.
    @Transactional(readOnly = true)
    public void requireCourseAccess(Long courseId, Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        Set<AdminPermission> permissions = permissionService.effectivePermissions(user);

        if (permissions.contains(AdminPermission.MANAGE_COURSES)
                || permissions.contains(AdminPermission.MANAGE_LESSONS)
                || permissions.contains(AdminPermission.MANAGE_ASSIGNMENTS)) {
            return;
        }

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Материалы доступны только ученику с назначенным доступом"
            );
        }

        LocalDate today = LocalDate.now(MOSCOW_ZONE);

        boolean allowed = accessRepository
                .findByUser_IdAndCourse_Id(user.getId(), courseId)
                .filter(access -> access.isEnabled()
                        && access.getAccessUntil() != null
                        && !access.getAccessUntil().isBefore(today))
                .isPresent();

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "У тебя нет действующего доступа к этому курсу"
            );
        }
    }

    // Проверяю доступ к курсу, которому принадлежит урок.
    @Transactional(readOnly = true)
    public void requireLessonAccess(Long lessonId, Authentication authentication) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new LessonNotFoundException(lessonId));

        requireCourseAccess(lesson.getCourse().getId(), authentication);
    }

    // Проверяю доступ к курсу, которому принадлежит задание.
    @Transactional(readOnly = true)
    public void requireAssignmentAccess(Assignment assignment, Authentication authentication) {
        requireCourseAccess(assignment.getLesson().getCourse().getId(), authentication);
    }
}
