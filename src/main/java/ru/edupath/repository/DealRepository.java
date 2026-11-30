
package ru.edupath.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import ru.edupath.entity.Deal;

// Создаю репозиторий для работы со сделками CRM.
@Repository
public interface DealRepository extends JpaRepository<Deal, Long> {

    // Получаю сделки выбранного этапа, начиная с самых новых.
    List<Deal> findAllByStageOrderByCreatedAtDesc(String stage);

    // Получаю все сделки, начиная с самых новых.
    List<Deal> findAllByOrderByCreatedAtDesc();
}
