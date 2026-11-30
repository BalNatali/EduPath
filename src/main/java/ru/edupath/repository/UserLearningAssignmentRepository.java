
package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.UserLearningAssignment;

import java.util.List;

// Получаю и сохраняю назначения учебных материалов ученикам.
public interface UserLearningAssignmentRepository
        extends JpaRepository<UserLearningAssignment, Long> {

    void deleteAllByCourse_Id(Long courseId);

    void deleteAllByLesson_Id(Long lessonId);

    void deleteAllByAssignment_Id(Long assignmentId);

    // Получаю назначения конкретного ученика по дате создания.
    List<UserLearningAssignment> findAllByUser_IdOrderByAssignedAtDesc(
            Long userId
    );

    // Проверяю, назначен ли урок этому ученику.
    boolean existsByUser_IdAndLesson_Id(
            Long userId,
            Long lessonId
    );

    // Проверяю, назначено ли задание этому ученику.
    boolean existsByUser_IdAndAssignment_Id(
            Long userId,
            Long assignmentId
    );

    // Получаю назначения конкретного курса.
    List<UserLearningAssignment> findAllByCourse_IdOrderByAssignedAtDesc(
            Long courseId
    );
}
