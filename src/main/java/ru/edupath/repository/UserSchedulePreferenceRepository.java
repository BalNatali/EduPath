package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.UserSchedulePreference;

import java.util.Optional;

// Получаю сохранённые предпочтения расписания ученика.
public interface UserSchedulePreferenceRepository
        extends JpaRepository<UserSchedulePreference, Long> {

    Optional<UserSchedulePreference> findByUser_Id(Long userId);
}