package ru.edupath.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.AdaptiveLearningSettings;
import ru.edupath.entity.User;
import ru.edupath.entity.AdminPermission;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.AdaptiveLearningSettingsRepository;
import ru.edupath.repository.UserRepository;

import java.time.LocalTime;

// Управляю настройками адаптивного обучения с доступом только для ADMIN.
@RestController
@RequestMapping("/api/admin/adaptive-learning-settings")
public class AdaptiveLearningSettingsController {

    private final AdaptiveLearningSettingsRepository settingsRepository;
    private final UserRepository userRepository;

        private final AdminPermissionService permissionService;
public AdaptiveLearningSettingsController(
            AdaptiveLearningSettingsRepository settingsRepository,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.settingsRepository = settingsRepository;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Проверяю роль пользователя перед чтением или изменением настроек.
    private void checkAdmin(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Требуется авторизация"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Учётная запись не найдена"
                ));

        if (!permissionService.effectivePermissions(user).contains(AdminPermission.MANAGE_SCHEDULES)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Недостаточно прав для выполнения этой операции"
            );
        }
    }

    // Получаю сохранённые настройки или создаю значения по умолчанию.
    @GetMapping
    public SettingsResponse getSettings(Authentication authentication) {
        checkAdmin(authentication);
        return toResponse(getOrCreateSettings());
    }

    // Сохраняю настройки после проверки допустимых значений.
    @PutMapping
    public SettingsResponse saveSettings(
            Authentication authentication,
            @Valid @RequestBody SettingsRequest request
    ) {
        checkAdmin(authentication);

        AdaptiveLearningSettings settings = getOrCreateSettings();
        settings.setRecentAttemptsCount(request.recentAttemptsCount());
        settings.setMinimumAttemptsForReview(request.minimumAttemptsForReview());
        settings.setReviewErrorPercent(request.reviewErrorPercent());
        settings.setRecommendationsPerWeek(request.recommendationsPerWeek());
        settings.setRecommendedMinutes(request.recommendedMinutes());
        settings.setStartTime(request.startTime());
        settings.setWeekdaysOnly(request.weekdaysOnly());

        return toResponse(settingsRepository.save(settings));
    }

    private AdaptiveLearningSettings getOrCreateSettings() {
        return settingsRepository.findById(1L).orElseGet(() -> {
            AdaptiveLearningSettings settings = new AdaptiveLearningSettings();
            return settingsRepository.save(settings);
        });
    }

    private SettingsResponse toResponse(AdaptiveLearningSettings settings) {
        return new SettingsResponse(
                settings.getRecentAttemptsCount(),
                settings.getMinimumAttemptsForReview(),
                settings.getReviewErrorPercent(),
                settings.getRecommendationsPerWeek(),
                settings.getRecommendedMinutes(),
                settings.getStartTime(),
                settings.isWeekdaysOnly(),
                settings.getUpdatedAt()
        );
    }

    public record SettingsRequest(
            @Min(1) @Max(20) int recentAttemptsCount,
            @Min(1) @Max(20) int minimumAttemptsForReview,
            @Min(1) @Max(100) int reviewErrorPercent,
            @Min(1) @Max(7) int recommendationsPerWeek,
            @Min(10) @Max(180) int recommendedMinutes,
            LocalTime startTime,
            boolean weekdaysOnly
    ) {
    }

    public record SettingsResponse(
            int recentAttemptsCount,
            int minimumAttemptsForReview,
            int reviewErrorPercent,
            int recommendationsPerWeek,
            int recommendedMinutes,
            LocalTime startTime,
            boolean weekdaysOnly,
            java.time.LocalDateTime updatedAt
    ) {
    }
}
