package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.edupath.entity.UserCourseAccess;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// Получаю и сохраняю сведения о доступе учеников к курсам.
@Repository
public interface UserCourseAccessRepository
        extends JpaRepository<UserCourseAccess, Long> {

    // Получаю доступы конкретного пользователя.
    List<UserCourseAccess> findAllByUser_IdOrderByUpdatedAtDesc(
            Long userId
    );

    // Получаю все назначения пользователя для адаптивного расписания.
    default List<UserCourseAccess> findByUserId(Long userId) {
        return findAllByUser_IdOrderByUpdatedAtDesc(userId);
    }

    // Нахожу существующий доступ ученика к определённому курсу.
    Optional<UserCourseAccess> findByUser_IdAndCourse_Id(
            Long userId,
            Long courseId
    );

    // Проверяю, существует ли запись доступа для ученика и курса.
    boolean existsByUser_IdAndCourse_Id(
            Long userId,
            Long courseId
    );

    void deleteAllByCourse_Id(Long courseId);

    // Получаю учеников с включённым и ещё действующим доступом к курсу.
    List<UserCourseAccess>
    findAllByCourse_IdAndEnabledTrueAndAccessUntilGreaterThanEqual(
            Long courseId,
            LocalDate accessUntil
    );
}