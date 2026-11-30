package ru.edupath.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.ProfileResponse;
import ru.edupath.dto.ProfileUpdateRequest;
import ru.edupath.entity.User;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AdminPermissionService;

import java.time.DateTimeException;
import java.time.ZoneId;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final UserRepository userRepository;
    private final AdminPermissionService permissionService;

    public ProfileController(
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Получаю пользователя только из текущей авторизации.
    private User getCurrentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));
    }

    // Возвращаю безопасный профиль без пароля и его хеша.
    @GetMapping
    public ProfileResponse getProfile() {
        return toResponse(getCurrentUser());
    }

    // Сохраняю имя, контакты и часовой пояс пользователя.
    @PutMapping
    public ProfileResponse updateProfile(
            @Valid @RequestBody ProfileUpdateRequest request
    ) {
        User user = getCurrentUser();

        String fullName = request.getFullName()
                .trim()
                .replaceAll("\\s+", " ");

        if (fullName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажи имя"
            );
        }

        user.setFullName(fullName);
        user.setPhone(normalizeNullable(request.getPhone()));
        user.setTelegramUsername(
                normalizeTelegram(request.getTelegramUsername())
        );

        // Проверяю часовой пояс перед сохранением.
        String requestedTimeZone = normalizeNullable(request.getTimeZone());

        if (requestedTimeZone != null) {
            if (!ZoneId.getAvailableZoneIds().contains(requestedTimeZone)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Выбери действительный часовой пояс"
                );
            }

            try {
                ZoneId.of(requestedTimeZone);
            } catch (DateTimeException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Выбери действительный часовой пояс"
                );
            }

            user.setTimeZone(requestedTimeZone);
        }

        return toResponse(userRepository.save(user));
    }

    // Превращаю пустые контактные поля в null.
    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    // Убираю символ @ в начале имени Telegram.
    private String normalizeTelegram(String value) {
        String normalized = normalizeNullable(value);

        if (normalized == null) {
            return null;
        }

        return normalized.startsWith("@")
                ? normalized.substring(1)
                : normalized;
    }

    // Формирую DTO профиля, не раскрывая внутренние данные пользователя.
    private ProfileResponse toResponse(User user) {
        Long parentId = user.getParent() == null
                ? null
                : user.getParent().getId();

        ProfileResponse response = new ProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getFirstName(),
                user.getRole().name(),
                parentId,
                user.getPhone(),
                user.getTelegramUsername(),
                user.getTimeZone()
        );

        response.setAdminPermissions(
                permissionService.effectivePermissions(user).stream()
                        .map(Enum::name)
                        .collect(java.util.stream.Collectors.toSet())
        );
        return response;
    }
}