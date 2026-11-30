package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.StudentDeal;
import ru.edupath.entity.User;
import ru.edupath.entity.AdminPermission;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.StudentDealService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Предоставляю CRM API для отдельной воронки учеников.
@RestController
@RequestMapping("/api/crm/students")
public class StudentDealsController {

    private final StudentDealService studentDealService;
    private final UserRepository userRepository;

        private final AdminPermissionService permissionService;
public StudentDealsController(
            StudentDealService studentDealService,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.studentDealService = studentDealService;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Проверяю авторизацию и право открывать CRM.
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

    // Получаю карточки учеников и сведения о доступе к каждому курсу.
    @GetMapping
    @Transactional(readOnly = true)
    public List<StudentDealResponse> getStudents(
            Authentication authentication
    ) {
        checkAdmin(authentication);

        return studentDealService.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Перевожу карточку на выбранный этап воронки.
    @PutMapping("/{id}/stage")
    @Transactional
    public StudentDealResponse changeStage(
            @PathVariable Long id,
            @RequestBody ChangeStudentStageRequest request,
            Authentication authentication
    ) {
        checkAdmin(authentication);

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Не передан этап карточки"
            );
        }

        return toResponse(
                studentDealService.changeStage(id, request.stage())
        );
    }

    // Подготавливаю данные карточки без передачи JPA-сущностей наружу.
    private StudentDealResponse toResponse(StudentDeal deal) {
        Long studentId = deal.getStudent() == null
                ? null
                : deal.getStudent().getId();

        String studentName = deal.getStudent() == null
                ? "Ученик"
                : deal.getStudent().getFullName();

        String studentEmail = deal.getStudent() == null
                ? null
                : deal.getStudent().getEmail();

        Long courseId = deal.getCourse() == null
                ? null
                : deal.getCourse().getId();

        String courseTitle = deal.getCourse() == null
                ? "Курс не указан"
                : deal.getCourse().getTitle();

        Long accessId = deal.getCourseAccess() == null
                ? null
                : deal.getCourseAccess().getId();

        boolean accessEnabled = deal.getCourseAccess() != null
                && deal.getCourseAccess().isEnabled();

        return new StudentDealResponse(
                deal.getId(),
                studentId,
                studentName,
                studentEmail,
                courseId,
                courseTitle,
                accessId,
                deal.getAccessUntil(),
                accessEnabled,
                deal.getStage(),
                deal.getCreatedAt(),
                deal.getUpdatedAt()
        );
    }

    public record ChangeStudentStageRequest(String stage) {
    }

    public record StudentDealResponse(
            Long id,
            Long studentId,
            String studentName,
            String studentEmail,
            Long courseId,
            String courseTitle,
            Long courseAccessId,
            LocalDate accessUntil,
            boolean accessEnabled,
            String stage,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }
}