package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.DailyGoalCompletion;

import java.time.LocalDate;

// Получаю историю выполнения дневных целей учеников.
public interface DailyGoalCompletionRepository
        extends JpaRepository<DailyGoalCompletion, Long> {

    // Проверяю, была ли цель уже выполнена в указанную дату.
    boolean existsByUser_IdAndCompletedDate(
            Long userId,
            LocalDate completedDate
    );

    // Считаю количество разных дней с выполненной дневной целью.
    long countByUser_Id(Long userId);
}
