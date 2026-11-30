package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.UserScheduleHistory;

import java.util.List;

// Получаю историю изменений расписания ученика.
public interface UserScheduleHistoryRepository
        extends JpaRepository<UserScheduleHistory, Long> {

    // Получаю все версии расписания в хронологическом порядке.
    List<UserScheduleHistory> findAllByUser_IdOrderByEffectiveFromAsc(
            Long userId
    );
}