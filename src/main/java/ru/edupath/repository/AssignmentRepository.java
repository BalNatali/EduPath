package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.Assignment;

import java.util.List;

// Создаю репозиторий для работы с заданиями в базе данных
public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    // Получаю все задания выбранного урока по порядку
    List<Assignment> findByLessonIdOrderByOrderNumberAsc(Long lessonId);

    // Ищу задания выбранного урока по части названия без учёта регистра
    List<Assignment> findByLessonIdAndTitleContainingIgnoreCaseOrderByOrderNumberAsc(
            Long lessonId,
            String title
    );

    // Проверяю, занят ли порядковый номер задания в выбранном уроке
    boolean existsByLessonIdAndOrderNumber(Long lessonId, Integer orderNumber);
}
