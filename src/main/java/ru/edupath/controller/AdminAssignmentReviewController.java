package ru.edupath.controller;


import ru.edupath.service.AdaptiveScheduleService;
import ru.edupath.service.AdminPermissionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.AssignmentAttemptResponse;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.AssignmentAttempt;
import ru.edupath.entity.User;
import ru.edupath.repository.AssignmentAttemptRepository;
import ru.edupath.repository.UserRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

// Управляю отдельной CRM преподавателей для проверки ответов учеников.
@RestController
@RequestMapping("/api/admin/assignment-reviews")
public class AdminAssignmentReviewController {

    private final AssignmentAttemptRepository attempts;
    private final UserRepository users;
    private final AdminPermissionService permissionService;

    private final AdaptiveScheduleService adaptiveScheduleService;
    public AdminAssignmentReviewController(
            AssignmentAttemptRepository attempts,
            UserRepository users,
            AdaptiveScheduleService adaptiveScheduleService,
            AdminPermissionService permissionService
    ) {
        this.attempts = attempts;
        this.users = users;
        this.adaptiveScheduleService = adaptiveScheduleService;
        this.permissionService = permissionService;
    }

    // Проверяю, что запрос выполняет сотрудник с правами на проверку работ.
    private User reviewer(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Требуется авторизация"
            );
        }

        User user = users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        if (!permissionService.effectivePermissions(user).contains(AdminPermission.MANAGE_ASSIGNMENTS)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Нет прав на проверку заданий"
            );
        }

        return user;
    }

    // Получаю новые работы, ожидающие проверки.
    @GetMapping("/pending")
    @Transactional(readOnly = true)
    public List<AssignmentAttemptResponse> pending(
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String direction,
            Authentication auth
    ) {
        reviewer(auth);
        return getByStatus("PENDING_REVIEW", subject, direction);
    }

    // Получаю работы, которые преподаватель уже взял в работу.
    @GetMapping("/in-progress")
    @Transactional(readOnly = true)
    public List<AssignmentAttemptResponse> inProgress(
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String direction,
            Authentication auth
    ) {
        reviewer(auth);
        return getByStatus("IN_PROGRESS", subject, direction);
    }

    // Получаю завершённые проверки.
    @GetMapping("/checked")
    @Transactional(readOnly = true)
    public List<AssignmentAttemptResponse> checked(
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String direction,
            Authentication auth
    ) {
        reviewer(auth);
        return getByStatus("CHECKED", subject, direction);
    }

    // Получаю работы выбранного этапа с учётом фильтров.
    private List<AssignmentAttemptResponse> getByStatus(
            String status,
            String subject,
            String direction
    ) {
        return attempts.findAllByReviewStatusOrderByAttemptedAtAsc(status)
                .stream()
                .filter(attempt -> matchesFilters(attempt, subject, direction))
                .map(this::toResponse)
                .toList();
    }

    // Сопоставляю работу с выбранным предметом и направлением.
    private boolean matchesFilters(
            AssignmentAttempt attempt,
            String subject,
            String direction
    ) {
        var course = attempt.getAssignment().getLesson().getCourse();

        String courseTitle = course == null
                ? ""
                : safe(course.getTitle());

        String sectionName = "";

        if (course != null && course.getSection() != null) {
            sectionName = safe(course.getSection().getName());
        }

        boolean subjectMatches = subject == null || subject.isBlank()
                || courseTitle.equalsIgnoreCase(subject.trim());

        boolean directionMatches = direction == null || direction.isBlank()
                || sectionName.equalsIgnoreCase(direction.trim());

        return subjectMatches && directionMatches;
    }

    // Перевожу новую работу в этап «В работе».
    @PutMapping("/{attemptId}/start")
    @Transactional
    public AssignmentAttemptResponse start(
            @PathVariable Long attemptId,
            Authentication auth
    ) {
        reviewer(auth);

        AssignmentAttempt attempt = getAttempt(attemptId);

        if (!"PENDING_REVIEW".equals(attempt.getReviewStatus())
                && !"IN_PROGRESS".equals(attempt.getReviewStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Эту работу нельзя взять в работу"
            );
        }

        attempt.setReviewStatus("IN_PROGRESS");

        return toResponse(attempts.save(attempt));
    }

    // Сохраняю оценку и комментарий и завершаю проверку.
    @PutMapping("/{attemptId}/review")
    @Transactional
    public AssignmentAttemptResponse review(
            @PathVariable Long attemptId,
            @Valid @RequestBody ReviewRequest request,
            Authentication auth
    ) {
        User staff = reviewer(auth);
        AssignmentAttempt attempt = getAttempt(attemptId);

        if (!"PENDING_REVIEW".equals(attempt.getReviewStatus())
                && !"IN_PROGRESS".equals(attempt.getReviewStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Эта работа уже проверена"
            );
        }

        attempt.setTeacherGrade(request.grade());
        // Считаю оценку от 3 до 5 успешным результатом для адаптивного плана.
        attempt.setCorrect(request.grade() >= 3);
        attempt.setTeacherComment(request.comment().trim());
        attempt.setReviewedAt(LocalDateTime.now());
        attempt.setReviewedBy(staff.getFullName());
        attempt.setReviewStatus("CHECKED");

        AssignmentAttempt saved = attempts.save(attempt);
        adaptiveScheduleService.rebuildIfConfigured(saved.getUser());
        return toResponse(saved);
    }

    // Загружаю файл с обратной связью преподавателя.
    @PostMapping(
            value = "/{attemptId}/teacher-file",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @Transactional
    public AssignmentAttemptResponse uploadTeacherFile(
            @PathVariable Long attemptId,
            @RequestParam("file") MultipartFile file,
            Authentication auth
    ) {
        reviewer(auth);

        AssignmentAttempt attempt = getAttempt(attemptId);

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выберите файл"
            );
        }

        if (file.getSize() > 15L * 1024L * 1024L) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Размер файла не должен превышать 15 МБ"
            );
        }

        String originalName = file.getOriginalFilename() == null
                ? "feedback"
                : file.getOriginalFilename();

        String extension = "";
        int dot = originalName.lastIndexOf('.');

        if (dot >= 0) {
            extension = originalName.substring(dot).toLowerCase(Locale.ROOT);
        }

        Set<String> allowedExtensions = Set.of(
                ".pdf", ".doc", ".docx",
                ".ppt", ".pptx",
                ".xls", ".xlsx",
                ".txt", ".png", ".jpg",
                ".jpeg", ".zip"
        );

        if (!allowedExtensions.contains(extension)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Формат файла не поддерживается"
            );
        }

        try {
            Path directory = Paths.get("uploads/teacher-feedback")
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(directory);

            String storedName = UUID.randomUUID() + extension;
            Path destination = directory.resolve(storedName).normalize();

            if (!destination.startsWith(directory)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Некорректное имя файла"
                );
            }

            file.transferTo(destination);

            attempt.setTeacherFileUrl(
                    "/uploads/teacher-feedback/" + storedName
            );

            attempt.setTeacherFileName(originalName);

            return toResponse(attempts.save(attempt));

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Не удалось сохранить файл"
            );
        }
    }

    // Получаю ответ по его идентификатору.
    private AssignmentAttempt getAttempt(Long attemptId) {
        return attempts.findById(attemptId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ответ ученика не найден"
                ));
    }

    // Формирую данные для преподавательской CRM и личного кабинета ученика.
    private AssignmentAttemptResponse toResponse(AssignmentAttempt attempt) {
        var assignment = attempt.getAssignment();
        var lesson = assignment.getLesson();
        var course = lesson.getCourse();

        String subject = course == null
                ? null
                : course.getTitle();

        String direction = course == null || course.getSection() == null
                ? null
                : course.getSection().getName();

        return new AssignmentAttemptResponse(
                attempt.getId(),
                assignment.getId(),
                assignment.getTitle(),
                lesson.getId(),
                lesson.getTitle(),
                attempt.getSubmittedAnswer(),
                attempt.isCorrect(),
                attempt.getAttemptedAt(),
                attempt.getReviewStatus(),
                attempt.getTeacherComment(),
                attempt.getTeacherGrade(),
                attempt.getReviewedAt(),
                attempt.getReviewedBy(),
                attempt.getUser().getId(),
                attempt.getUser().getFullName(),
                subject,
                direction,
                assignment.getFileUrl(),
                assignment.getFileName(),
                attempt.getTeacherFileUrl(),
                attempt.getTeacherFileName()
        );
    }

    // Защищаю фильтрацию от пустых значений.
    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    public record ReviewRequest(
            @NotNull @Min(1) @Max(5) Integer grade,
            @NotBlank @Size(max = 2000) String comment
    ) {
    }
}