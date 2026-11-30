
package ru.edupath.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import ru.edupath.entity.Task;

// Создаю репозиторий для сохранения и поиска задач CRM в базе данных.
@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    // Получаю задачи конкретного менеджера, начиная с ближайшего срока.
    List<Task> findAllByManagerEmailIgnoreCaseOrderByDueAtAsc(String managerEmail);

    // Получаю все задачи, отсортированные по сроку выполнения.
    List<Task> findAllByOrderByDueAtAsc();

    // Получаю задачи по статусу.
    List<Task> findAllByStatusOrderByDueAtAsc(String status);

    // Получаю задачи, связанные с конкретной сделкой.
    List<Task> findAllByDealIdOrderByDueAtAsc(Long dealId);
}
