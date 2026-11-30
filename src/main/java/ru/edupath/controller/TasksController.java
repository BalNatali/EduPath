package ru.edupath.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Task;
import ru.edupath.entity.User;
import ru.edupath.entity.AdminPermission;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.service.TaskService;

import java.time.LocalDateTime;
import java.util.List;

// Предоставляю API для создания, редактирования и выполнения задач CRM.
@RestController
@RequestMapping("/api/tasks")
public class TasksController {

    private final TaskService taskService;
    private final UserRepository userRepository;
    private final AdminPermissionService permissionService;

    public TasksController(
            TaskService taskService,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.taskService = taskService;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Проверяю права администратора.
    private void checkAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Требуется авторизация"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        if (!permissionService.effectivePermissions(user)
                .contains(AdminPermission.MANAGE_CRM)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Недостаточно прав для работы с CRM"
            );
        }
    }

    // Получаю задачи с необязательной фильтрацией по ответственному или сделке.
    @GetMapping
    public List<Task> getTasks(
            @RequestParam(required = false) String managerEmail,
            @RequestParam(required = false) Long dealId,
            Authentication authentication
    ) {
        checkAdmin(authentication);

        if (dealId != null) {
            return taskService.getTasksByDeal(dealId);
        }

        if (managerEmail != null && !managerEmail.isBlank()) {
            return taskService.getTasksByManager(managerEmail);
        }

        return taskService.getAllTasks();
    }

    @GetMapping("/{id}")
    public Task getTask(
            @PathVariable Long id,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        return taskService.getTaskById(id);
    }

    // Создаю задачу с обязательным ответственным.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Task createTask(
            @Valid @RequestBody TaskRequest request,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        return taskService.createTask(toTask(request));
    }

    @PutMapping("/{id}")
    public Task updateTask(
            @PathVariable Long id,
            @Valid @RequestBody TaskRequest request,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        return taskService.updateTask(id, toTask(request));
    }

    // Отмечаю задачу выполненной или меняю её статус.
    @PatchMapping("/{id}/status")
    public Task updateTaskStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        return taskService.updateTaskStatus(id, request.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(
            @PathVariable Long id,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        taskService.deleteTask(id);
    }

    // Преобразую запрос в сущность задачи.
    private Task toTask(TaskRequest request) {
        Task task = new Task();
        task.setTitle(request.title().trim());
        task.setDescription(request.description());
        task.setClientName(request.clientName());
        task.setDealId(request.dealId());
        task.setManagerEmail(request.managerEmail());
        task.setDueAt(request.dueAt());
        task.setStatus(request.status());
        return task;
    }

    public record TaskRequest(
            @NotBlank(message = "Укажите название задачи")
            @Size(max = 200)
            String title,

            @Size(max = 2000)
            String description,

            @Size(max = 150)
            String clientName,

            Long dealId,

            @NotBlank(message = "Назначьте ответственного")
            @Size(max = 200)
            String managerEmail,

            LocalDateTime dueAt,

            @Size(max = 30)
            String status
    ) {
    }

    public record StatusRequest(
            @NotBlank(message = "Укажите статус задачи")
            String status
    ) {
    }
}