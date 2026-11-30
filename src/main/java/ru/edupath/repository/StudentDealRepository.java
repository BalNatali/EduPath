
package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.edupath.entity.StudentDeal;

import java.util.List;
import java.util.Optional;

// Получаю и сохраняю карточки учеников в CRM.
@Repository
public interface StudentDealRepository
        extends JpaRepository<StudentDeal, Long> {

    boolean existsByCourse_Id(Long courseId);

    // Нахожу карточку, связанную с конкретной записью доступа.
    Optional<StudentDeal> findByCourseAccess_Id(Long courseAccessId);

    // Получаю все карточки ученика.
    List<StudentDeal> findAllByStudent_IdOrderByCreatedAtDesc(
            Long studentId
    );

    // Получаю карточки конкретного этапа воронки.
    List<StudentDeal> findAllByStageOrderByAccessUntilAsc(
            String stage
    );

    // Проверяю, есть ли карточка по конкретному доступу.
    boolean existsByCourseAccess_Id(Long courseAccessId);
}
