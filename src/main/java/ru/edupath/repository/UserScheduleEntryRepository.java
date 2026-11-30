package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.UserScheduleEntry;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// Получаю и сохраняю индивидуальное расписание пользователей.
public interface UserScheduleEntryRepository
        extends JpaRepository<UserScheduleEntry, Long> {

    void deleteAllByCourse_Id(Long courseId);

    void deleteAllByLesson_Id(Long lessonId);

    void deleteAllByAssignment_Id(Long assignmentId);

    // Вывожу события пользователя по дате и времени.
    List<UserScheduleEntry> findAllByUser_IdOrderByScheduledDateAscStartTimeAsc(
            Long userId
    );

    // Проверяю, что событие принадлежит указанному пользователю.
    boolean existsByIdAndUser_Id(Long id, Long userId);

    Optional<UserScheduleEntry> findByIdAndUser_Id(
            Long id,
            Long userId
    );

    // Сохраняю прошлые рекомендации и удаляю только будущие.
    void deleteAllByUser_IdAndGeneratedTrueAndScheduledDateGreaterThanEqual(
            Long userId,
            LocalDate date
    );

    // Оставляю старый метод для совместимости с существующим кодом.
    void deleteAllByUser_IdAndGeneratedTrue(Long userId);

    void deleteByUser_IdAndLesson_IdAndGeneratedTrue(
            Long userId,
            Long lessonId
    );
}
