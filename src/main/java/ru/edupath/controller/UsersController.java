
package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.entity.User;
import ru.edupath.repository.UserRepository;

// Создаю REST API для проверки доступа к административным данным пользователей.
@RestController
@RequestMapping("/api/admin/users-access")
public class UsersController {

    private final UserRepository userRepository;

    public UsersController(UserRepository userRepository) {
        this.userRepository = userRepository;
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

        if (user.getRole() == null
                || !"ADMIN".equalsIgnoreCase(user.getRole().toString())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Доступ разрешён только администратору"
            );
        }
    }

    // Проверяю права администратора отдельным защищённым запросом.
    @GetMapping
    public String checkAdminAccess(Authentication authentication) {
        checkAdmin(authentication);
        return "Доступ разрешён";
    }
}
