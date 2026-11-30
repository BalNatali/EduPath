
package ru.edupath.repository;

import ru.edupath.entity.GamificationProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Получаю и сохраняю игровые профили учеников.
public interface GamificationProfileRepository
        extends JpaRepository<GamificationProfile, Long> {

    // Ищу игровой профиль по идентификатору аккаунта ученика.
    Optional<GamificationProfile> findByUser_Id(Long userId);

    // Проверяю, создан ли игровой профиль для ученика.
    boolean existsByUser_Id(Long userId);
}
