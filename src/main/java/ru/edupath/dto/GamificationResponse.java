package ru.edupath.dto;

import java.time.LocalDate;

// Передаю в кабинет ученика игровые показатели и состояние серии занятий.
public record GamificationResponse(
        Integer totalXp,
        Integer currentStreak,
        Integer longestStreak,
        Integer streakFreezeCount,
        Integer dailyXp,
        Integer dailyGoalXp,
        boolean dailyGoalCompleted,
        Integer level,
        Integer xpToNextLevel,
        LocalDate lastActivityDate,
        boolean streakFrozen,
        String streakMessage
) {
}
