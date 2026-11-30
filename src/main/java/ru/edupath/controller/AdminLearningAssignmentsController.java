package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ru.edupath.service.UserLearningAssignmentService;

import java.time.LocalDateTime;
import java.util.Map;

// Создаю контроллер для массового назначения уроков и заданий ученикам.
@RestController
@RequestMapping("/api/admin/learning-assignments")
public class AdminLearningAssignmentsController {

    private final UserLearningAssignmentService assignmentService;

    // Получаю сервис, который создаёт назначения ученикам.
    public AdminLearningAssignmentsController(
            UserLearningAssignmentService assignmentService
    ) {
        this.assignmentService = assignmentService;
    }

    // Назначаю выбранный урок всем ученикам с действующим доступом к курсу.
    @PostMapping("/courses/{courseId}/lessons")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ASSIGNMENTS')")
    public ResponseEntity<?> assignLesson(
            @PathVariable Long courseId,
            @RequestBody LessonAssignmentRequest request
    ) {
        try {
            UserLearningAssignmentService.Result result =
                    assignmentService.assignLesson(
                            courseId,
                            request.lessonId(),
                            request.dueAt()
                    );

            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // Назначаю выбранное задание всем ученикам с действующим доступом к курсу.
    @PostMapping("/courses/{courseId}/assignments")
    @PreAuthorize("hasAuthority('PERM_MANAGE_ASSIGNMENTS')")
    public ResponseEntity<?> assignAssignment(
            @PathVariable Long courseId,
            @RequestBody AssignmentAssignmentRequest request
    ) {
        try {
            UserLearningAssignmentService.Result result =
                    assignmentService.assignAssignment(
                            courseId,
                            request.assignmentId(),
                            request.dueAt()
                    );

            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // Получаю идентификатор урока и необязательный срок выполнения.
    public record LessonAssignmentRequest(
            Long lessonId,
            LocalDateTime dueAt
    ) {
    }

    // Получаю идентификатор задания и необязательный срок выполнения.
    public record AssignmentAssignmentRequest(
            Long assignmentId,
            LocalDateTime dueAt
    ) {
    }
}