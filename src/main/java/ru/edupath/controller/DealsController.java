package ru.edupath.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Deal;
import ru.edupath.entity.User;
import ru.edupath.entity.AdminPermission;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.service.DealService;

import java.math.BigDecimal;
import java.util.List;

// Предоставляю API для создания, редактирования и перемещения сделок CRM.
@RestController
@RequestMapping("/api/deals")
public class DealsController {

    private final DealService dealService;
    private final UserRepository userRepository;
    private final AdminPermissionService permissionService;

    public DealsController(
            DealService dealService,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.dealService = dealService;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Проверяю, что запрос выполняет администратор.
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

    @GetMapping
    public List<Deal> getAllDeals(Authentication authentication) {
        checkAdmin(authentication);
        return dealService.getAllDeals();
    }

    @GetMapping("/{id}")
    public Deal getDeal(
            @PathVariable Long id,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        return dealService.getDealById(id);
    }

    // Создаю сделку в переданном этапе, а не принудительно в «Новая».
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Deal createDeal(
            @Valid @RequestBody DealRequest request,
            Authentication authentication
    ) {
        checkAdmin(authentication);

        return dealService.createDeal(
                request.clientName(),
                request.phone(),
                request.email(),
                request.courseId(),
                request.amount(),
                request.comment(),
                request.stage(),
                request.responsibleId()
        );
    }

    @PutMapping("/{id}/stage")
    public Deal updateStage(
            @PathVariable Long id,
            @Valid @RequestBody StageRequest request,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        return dealService.updateStage(id, request.stage());
    }

    @PutMapping("/{id}")
    public Deal updateDeal(
            @PathVariable Long id,
            @Valid @RequestBody DealRequest request,
            Authentication authentication
    ) {
        checkAdmin(authentication);

        return dealService.updateDeal(
                id,
                request.clientName(),
                request.phone(),
                request.email(),
                request.courseId(),
                request.amount(),
                request.comment(),
                request.stage(),
                request.responsibleId()
        );
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDeal(
            @PathVariable Long id,
            Authentication authentication
    ) {
        checkAdmin(authentication);
        dealService.deleteDeal(id);
    }

    public record DealRequest(
            @NotBlank(message = "Укажите имя клиента")
            @Size(max = 150)
            String clientName,

            @Size(max = 30)
            String phone,

            @Size(max = 150)
            String email,

            Long courseId,

            @DecimalMin(value = "0.0", message = "Сумма не может быть отрицательной")
            BigDecimal amount,

            @Size(max = 2000)
            String comment,

            String stage,

            @NotNull(message = "Назначьте ответственного")
            Long responsibleId
    ) {
    }

    public record StageRequest(
            @NotBlank(message = "Укажите этап сделки")
            String stage
    ) {
    }
}