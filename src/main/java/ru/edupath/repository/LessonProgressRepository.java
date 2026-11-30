package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.edupath.entity.LessonProgress;

import java.util.List;
import java.util.Optional;

// Получаю и сохраняю прогресс учеников по урокам.
public interface LessonProgressRepository
        extends JpaRepository<LessonProgress, Long> {

    boolean existsByLesson_Id(Long lessonId);

    // Нахожу прогресс конкретного ученика по конкретному уроку.
    Optional<LessonProgress> findByUser_IdAndLesson_Id(
            Long userId,
            Long lessonId
    );

    // Использую короткий метод в адаптивном планировщике.
    default Optional<LessonProgress> findByUserIdAndLessonId(
            Long userId,
            Long lessonId
    ) {
        return findByUser_IdAndLesson_Id(userId, lessonId);
    }

    // Получаю весь прогресс выбранного ученика.
    List<LessonProgress> findAllByUser_IdOrderByUpdatedAtDesc(
            Long userId
    );

    // Использую короткий метод для получения истории обучения.
    default List<LessonProgress> findByUserId(Long userId) {
        return findAllByUser_IdOrderByUpdatedAtDesc(userId);
    }

    // Получаю прогресс ученика по урокам конкретного курса.
    List<LessonProgress> findAllByUser_IdAndLesson_Course_IdOrderByUpdatedAtDesc(
            Long userId,
            Long courseId
    );

    // Считаю только фактически завершённые уроки ученика.
    long countByUser_IdAndCompletedAtIsNotNull(Long userId);

    // Считаю разные курсы, в которых ученик завершил хотя бы один урок.
    @Query("""
            SELECT COUNT(DISTINCT progress.lesson.course.id)
            FROM LessonProgress progress
            WHERE progress.user.id = :userId
              AND progress.completedAt IS NOT NULL
            """)
    long countDistinctCompletedCourses(
            @Param("userId") Long userId
    );
}
