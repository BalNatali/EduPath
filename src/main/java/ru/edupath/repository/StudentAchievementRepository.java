package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.StudentAchievement;

import java.util.List;

// Получаю и сохраняю достижения учеников.
public interface StudentAchievementRepository
        extends JpaRepository<StudentAchievement, Long> {

    // Проверяю, получал ли ученик конкретное достижение.
    boolean existsByUser_IdAndAchievementCode(
            Long userId,
            String achievementCode
    );

    // Получаю все достижения ученика по времени получения.
    List<StudentAchievement> findAllByUser_IdOrderByEarnedAtDesc(
            Long userId
    );
}
