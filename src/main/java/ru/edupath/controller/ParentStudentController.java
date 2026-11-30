
package ru.edupath.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.dto.LinkStudentRequest;
import ru.edupath.dto.ProfileResponse;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.UserRepository;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/profile")
public class ParentStudentController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ParentStudentController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Получаю текущего пользователя по данным авторизации.
    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        return userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));
    }

    // Привязываю аккаунт ученика к аккаунту вошедшего родителя.
    @PostMapping("/link-student")
    public ProfileResponse linkStudent(
            @Valid @RequestBody LinkStudentRequest request
    ) {
        User parent = getCurrentUser();

        // Проверяю роль перед разрешением привязки.
        if (parent.getRole() != UserRole.PARENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Привязывать учеников может только родитель"
            );
        }

        // Нахожу ученика по указанной почте.
        String studentEmail = request.getStudentEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        User student = userRepository
                .findByEmailIgnoreCase(studentEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ученик с такой почтой и паролем не найден"
                ));

        // Проверяю пароль ученика, чтобы привязать можно было только свой аккаунт ребёнка.
        // Сообщение одинаковое для неверного пароля и отсутствующего ученика, чтобы не раскрывать лишнего.
        if (!passwordEncoder.matches(request.getStudentPassword(), student.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Ученик с такой почтой и паролем не найден"
            );
        }

        // Проверяю, что аккаунт принадлежит ученику.
        if (student.getRole() != UserRole.STUDENT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Указанный аккаунт не является аккаунтом ученика"
            );
        }

        // Не разрешаю заменить уже назначенного другого родителя.
        if (student.getParent() != null
                && !student.getParent().getId().equals(parent.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "У ученика уже есть привязанный родитель"
            );
        }

        // Сохраняю связь родителя и ученика.
        if (student.getParent() == null) {
            student.setParent(parent);
            student = userRepository.save(student);
        }

        return toProfileResponse(student);
    }

    // Получаю список учеников текущего родителя.
    @GetMapping("/children")
    public List<ProfileResponse> getChildren() {
        User parent = getCurrentUser();

        // Ограничиваю доступ к списку детей родительским аккаунтом.
        if (parent.getRole() != UserRole.PARENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Список учеников доступен только родителю"
            );
        }

        // Выбираю только учеников, связанных с текущим родителем.
        return userRepository
                .findAllByParent_IdOrderByFullNameAsc(parent.getId())
                .stream()
                .map(this::toProfileResponse)
                .toList();
    }

    // Формирую ответ с данными пользователя без пароля и его хеша.
    private ProfileResponse toProfileResponse(User user) {
        Long parentId = user.getParent() == null
                ? null
                : user.getParent().getId();

        return new ProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                null,
                user.getRole().name(),
                parentId,
                user.getPhone(),
                user.getTelegramUsername(),
                user.getTimeZone()
        );
    }
}
