
package ru.edupath.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.dto.LessonProgressRequest;
import ru.edupath.dto.LessonProgressResponse;
import ru.edupath.dto.ProgressSummaryResponse;
import ru.edupath.entity.LessonProgress;
import ru.edupath.service.LessonProgressService;

import java.util.List;

// Предоставляю API учебного прогресса и активности ученика.
@RestController
@RequestMapping("/api/progress")
public class LessonProgressController {

    private final LessonProgressService progressService;

    public LessonProgressController(
            LessonProgressService progressService
    ) {
        this.progressService = progressService;
    }

    // Проверяю авторизацию перед выполнением запроса.
    private String getAuthenticatedEmail(Authentication authentication) {
        if (authentication == null
                || authentication.getName() == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        return authentication.getName();
    }

    // Сохраняю прогресс урока текущего ученика.
    @PostMapping("/lessons/{lessonId}")
    public LessonProgressResponse updateProgress(
            @PathVariable Long lessonId,
            @Valid @RequestBody LessonProgressRequest request,
            Authentication authentication
    ) {
        String email = getAuthenticatedEmail(authentication);

        LessonProgress progress = progressService.updateProgress(
                email,
                lessonId,
                request
        );

        return new LessonProgressResponse(progress);
    }

    // Фиксирую начало работы ученика с уроком без увеличения числа попыток.
    @PostMapping("/lessons/{lessonId}/started")
    public void recordLessonStarted(
            @PathVariable Long lessonId,
            Authentication authentication
    ) {
        String email = getAuthenticatedEmail(authentication);
        progressService.recordLessonStarted(email, lessonId);
    }

    // Засчитываю просмотр видео как учебную активность без XP.
    @PostMapping("/lessons/{lessonId}/video-activity")
    public void recordVideoActivity(
            @PathVariable Long lessonId,
            Authentication authentication
    ) {
        String email = getAuthenticatedEmail(authentication);
        progressService.recordVideoActivity(email, lessonId);
    }

    // Получаю список уроков и результатов текущего ученика.
    @GetMapping("/my")
    public List<LessonProgressResponse> getMyProgress(
            Authentication authentication
    ) {
        String email = getAuthenticatedEmail(authentication);
        return progressService.getMyProgress(email);
    }

    // Получаю сводную статистику текущего ученика.
    @GetMapping("/my/summary")
    public ProgressSummaryResponse getMyProgressSummary(
            Authentication authentication
    ) {
        String email = getAuthenticatedEmail(authentication);
        return progressService.getProgressSummary(email);
    }

    // Получаю прогресс ребёнка для родительского кабинета.
    @GetMapping("/children/{studentId}")
    public List<LessonProgressResponse> getChildProgress(
            @PathVariable Long studentId,
            Authentication authentication
    ) {
        String email = getAuthenticatedEmail(authentication);
        return progressService.getChildProgress(email, studentId);
    }
}
