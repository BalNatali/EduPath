package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Course;
import ru.edupath.entity.User;
import ru.edupath.entity.AdminPermission;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.UserRepository;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

// Передаю CRM существующие курсы и допустимых ответственных из базы данных.
@RestController
@RequestMapping("/api/crm/options")
public class CrmOptionsController {

    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

        private final AdminPermissionService permissionService;
public CrmOptionsController(
            CourseRepository courseRepository,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Проверяю, что запрос выполняет администратор.
    private void checkAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Требуется авторизация"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        if (!permissionService.effectivePermissions(user).contains(AdminPermission.MANAGE_CRM)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Недостаточно прав для выполнения этой операции"
            );
        }
    }

    // Возвращаю курсы с ценами и список сотрудников для автодополнения.
    @GetMapping
    public CrmOptionsResponse getOptions(Authentication authentication) {
        checkAdmin(authentication);

        List<CourseOption> courses = courseRepository.findAll()
                .stream()
                .filter(course -> course.getTitle() != null)
                .map(course -> new CourseOption(
                        course.getId(),
                        course.getTitle(),
                        course.getPrice()
                ))
                .sorted(Comparator.comparing(
                        CourseOption::title,
                        String.CASE_INSENSITIVE_ORDER
                ))
                .toList();

        List<ManagerOption> managers = userRepository.findAll()
                .stream()
                .filter(user ->
                        user.getRole() == UserRole.MANAGER
                                || user.getRole() == UserRole.LEADERSHIP
                )
                .map(user -> new ManagerOption(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getRole().name()
                ))
                .sorted(Comparator.comparing(
                        ManagerOption::fullName,
                        String.CASE_INSENSITIVE_ORDER
                ))
                .toList();

        return new CrmOptionsResponse(courses, managers);
    }

    public record CourseOption(
            Long id,
            String title,
            BigDecimal price
    ) {
    }

    public record ManagerOption(
            Long id,
            String fullName,
            String email,
            String role
    ) {
    }

    public record CrmOptionsResponse(
            List<CourseOption> courses,
            List<ManagerOption> managers
    ) {
    }
}