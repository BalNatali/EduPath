package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.AssignmentAttempt;

import java.util.List;

// Получаю сохранённые попытки выполнения заданий.
public interface AssignmentAttemptRepository
        extends JpaRepository<AssignmentAttempt, Long> {

    // Получаю историю попыток конкретного ученика.
    List<AssignmentAttempt> findAllByUser_IdOrderByAttemptedAtDesc(
            Long userId
    );

    // Возвращаю историю ответов для адаптивного планировщика.
    default List<AssignmentAttempt> findByUserId(Long userId) {
        return findAllByUser_IdOrderByAttemptedAtDesc(userId);
    }

    // Получаю работы по статусу проверки.
    List<AssignmentAttempt> findAllByReviewStatusOrderByAttemptedAtAsc(
            String reviewStatus
    );

    // Получаю попытки ученика по конкретному заданию.
    List<AssignmentAttempt> findAllByUser_IdAndAssignment_IdOrderByAttemptedAtDesc(
            Long userId,
            Long assignmentId
    );

    // Проверяю, есть ли у задания сохранённые ответы учеников.
    boolean existsByAssignment_Id(Long assignmentId);
}