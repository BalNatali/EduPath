package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.AdaptiveLearningSettings;

// Получаю сохранённые настройки адаптивного обучения.
public interface AdaptiveLearningSettingsRepository
        extends JpaRepository<AdaptiveLearningSettings, Long> {
}
