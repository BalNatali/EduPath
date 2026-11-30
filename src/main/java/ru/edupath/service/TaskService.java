package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Task;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.TaskRepository;
import ru.edupath.repository.UserRepository;

import java.util.List;
import java.util.Locale;

// Управляю задачами и проверяю, что ответственный является сотрудником CRM.
@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    public TaskService(
            TaskRepository taskRepository,
            UserRepository userRepository
    ) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
    }

    // Получаю задачи по ближайшему сроку.
    @Transactional(readOnly = true)
    public List<Task> getAllTasks() {
        return taskRepository.findAllByOrderByDueAtAsc();
    }

    // Получаю задачи конкретного ответственного.
    @Transactional(readOnly = true)
    public List<Task> getTasksByManager(String managerEmail) {
        return taskRepository
                .findAllByManagerEmailIgnoreCaseOrderByDueAtAsc(
                        managerEmail.trim()
                );
    }

    // Получаю задачи, связанные со сделкой.
    @Transactional(readOnly = true)
    public List<Task> getTasksByDeal(Long dealId) {
        return taskRepository.findAllByDealIdOrderByDueAtAsc(dealId);
    }

    // Получаю задачу по идентификатору.
    @Transactional(readOnly = true)
    public Task getTaskById(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Задача с ID " + id + " не найдена"
                ));
    }

    // Проверяю, что email принадлежит менеджеру или руководителю.
    private String validateManager(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Необходимо назначить ответственного за задачу"
            );
        }

        String normalizedEmail = email.trim();

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Ответственный сотрудник не найден"
                ));

        if (user.getRole() != UserRole.MANAGER
                && user.getRole() != UserRole.LEADERSHIP) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ответственным можно назначить только менеджера или руководителя"
            );
        }

        return user.getEmail();
    }

    // Проверяю допустимый статус задачи.
    private String normalizeStatus(String status, boolean creating) {
        if (status == null || status.isBlank()) {
            return creating ? "IN_PROGRESS" : null;
        }

        String normalized = status.trim().toUpperCase(Locale.ROOT);

        if (!List.of("OPEN", "IN_PROGRESS", "COMPLETED", "CANCELLED")
                .contains(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Неизвестный статус задачи"
            );
        }

        return normalized;
    }

    // Создаю задачу со статусом «В работе» по умолчанию.
    @Transactional
    public Task createTask(Task task) {
        task.setId(null);

        if (task.getTitle() == null || task.getTitle().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажите название задачи"
            );
        }

        task.setTitle(task.getTitle().trim());
        task.setManagerEmail(validateManager(task.getManagerEmail()));
        task.setStatus(normalizeStatus(task.getStatus(), true));

        return taskRepository.save(task);
    }

    // Обновляю задачу и её ответственного.
    @Transactional
    public Task updateTask(Long id, Task updatedTask) {
        Task task = getTaskById(id);

        if (updatedTask.getTitle() == null
                || updatedTask.getTitle().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажите название задачи"
            );
        }

        task.setTitle(updatedTask.getTitle().trim());
        task.setDescription(updatedTask.getDescription());
        task.setClientName(updatedTask.getClientName());
        task.setDealId(updatedTask.getDealId());
        task.setManagerEmail(validateManager(updatedTask.getManagerEmail()));
        task.setDueAt(updatedTask.getDueAt());

        String status = normalizeStatus(updatedTask.getStatus(), false);
        if (status != null) {
            task.setStatus(status);
        }

        return taskRepository.save(task);
    }

    // Меняю статус задачи без перезаписи остальных полей.
    @Transactional
    public Task updateTaskStatus(Long id, String status) {
        String normalizedStatus = normalizeStatus(status, false);

        if (normalizedStatus == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажите статус задачи"
            );
        }

        Task task = getTaskById(id);
        task.setStatus(normalizedStatus);

        return taskRepository.save(task);
    }

    // Удаляю задачу после проверки её существования.
    @Transactional
    public void deleteTask(Long id) {
        if (!taskRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Задача с ID " + id + " не найдена"
            );
        }

        taskRepository.deleteById(id);
    }
}