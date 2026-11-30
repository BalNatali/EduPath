package ru.edupath.dto;

import java.time.LocalDateTime;

// Передаю в кабинет ученика информацию об одном достижении.
public record AchievementResponse(
        String code,
        String title,
        String description,
        String icon,
        boolean earned,
        LocalDateTime earnedAt,
        long progress,
        long target
) {
}
