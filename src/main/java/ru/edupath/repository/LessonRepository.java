package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.Lesson;

import java.util.List;

// Создаю репозиторий для работы с уроками в базе данных.
public interface LessonRepository extends JpaRepository<Lesson, Long> {

    // Получаю все уроки выбранного курса по порядку.
    List<Lesson> findAllByCourse_IdOrderByOrderNumberAsc(Long courseId);

    // Возвращаю уроки курса в правильном порядке для адаптивного плана.
    default List<Lesson> findByCourseIdOrderByOrderIndexAsc(Long courseId) {
        return findAllByCourse_IdOrderByOrderNumberAsc(courseId);
    }

    // Ищу уроки выбранного курса по части названия без учёта регистра.
    List<Lesson> findAllByCourse_IdAndTitleContainingIgnoreCaseOrderByOrderNumberAsc(
            Long courseId,
            String title
    );

    // Проверяю, занят ли порядковый номер урока в выбранном курсе.
    boolean existsByCourse_IdAndOrderNumber(
            Long courseId,
            Integer orderNumber
    );

    // Проверяю, существует ли такой номер у другого урока того же курса.
    boolean existsByCourse_IdAndOrderNumberAndIdNot(
            Long courseId,
            Integer orderNumber,
            Long id
    );
}