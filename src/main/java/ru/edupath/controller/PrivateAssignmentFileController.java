
package ru.edupath.controller;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.AssignmentAttempt;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.AssignmentAttemptRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AdminPermissionService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

// Защищаю скачивание ученических работ и файлов обратной связи преподавателя.
@RestController
@RequestMapping("/api/assignment-files")
public class PrivateAssignmentFileController {

    private static final String SUBMISSION_PREFIX =
            "/uploads/assignments/files/";

    private static final String TEACHER_PREFIX =
            "/uploads/teacher-feedback/";

    private final AssignmentAttemptRepository attempts;
    private final UserRepository users;
    private final AdminPermissionService permissionService;

    public PrivateAssignmentFileController(
            AssignmentAttemptRepository attempts,
            UserRepository users,
            AdminPermissionService permissionService
    ) {
        this.attempts = attempts;
        this.users = users;
        this.permissionService = permissionService;
    }

    // Возвращаю файл только пользователю с правом доступа к конкретной работе.
    @GetMapping("/{attemptId}/{fileType}")
    public ResponseEntity<Resource> download(
            @PathVariable Long attemptId,
            @PathVariable String fileType,
            Authentication authentication
    ) {
        User currentUser = currentUser(authentication);

        AssignmentAttempt attempt = attempts.findById(attemptId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Работа не найдена"
                ));

        checkAccess(currentUser, attempt);

        String storedUrl;
        String fileName;

        if ("submission".equals(fileType)) {
            storedUrl = attempt.getSubmittedAnswer();
            fileName = null;
        } else if ("teacher".equals(fileType)) {
            storedUrl = attempt.getTeacherFileUrl();
            fileName = attempt.getTeacherFileName();
        } else {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл не найден"
            );
        }

        String expectedPrefix = "submission".equals(fileType)
                ? SUBMISSION_PREFIX
                : TEACHER_PREFIX;

        Path filePath = resolveFile(storedUrl, expectedPrefix);

        if (!Files.isRegularFile(filePath)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл не найден"
            );
        }

        if (fileName == null || fileName.isBlank()) {
            fileName = filePath.getFileName().toString();
        }

        fileName = safeFilename(fileName);

        try {
            Resource resource = new FileSystemResource(filePath);

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .contentLength(Files.size(filePath))
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment()
                                    .filename(fileName, StandardCharsets.UTF_8)
                                    .build()
                                    .toString()
                    )
                    .body(resource);

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Не удалось подготовить файл"
            );
        }
    }

    // Получаю пользователя из действующей JWT-авторизации.
    private User currentUser(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        return users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));
    }

    // Разрешаю доступ владельцу работы, его родителю и сотрудникам CRM.
    private void checkAccess(User currentUser, AssignmentAttempt attempt) {
        User student = attempt.getUser();

        // Владелец всегда видит свою работу, в том числе сотрудник, который проверяет платформу на себе.
        if (student.getId().equals(currentUser.getId())) {
            return;
        }

        // Разрешаю администратору полный доступ к ученическим работам.
        if (currentUser.getRole() == UserRole.ADMIN) {
            return;
        }

        // Проверяю индивидуальное разрешение сотрудника на работу с заданиями.
        if (currentUser.getRole().isStaff()) {
            if (permissionService.effectivePermissions(currentUser)
                    .contains(AdminPermission.MANAGE_ASSIGNMENTS)) {
                return;
            }
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Недостаточно прав для доступа к ученическим работам"
            );
        }

        if (currentUser.getRole() == UserRole.PARENT
                && student.getParent() != null
                && student.getParent().getId().equals(currentUser.getId())) {
            return;
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Нет доступа к этому файлу"
        );
    }

    // Проверяю путь файла и не допускаю выхода за пределы разрешённой папки.
    private Path resolveFile(String storedUrl, String expectedPrefix) {
        if (storedUrl == null || !storedUrl.startsWith(expectedPrefix)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл не найден"
            );
        }

        String filename = storedUrl.substring(expectedPrefix.length());

        if (filename.isBlank()
                || filename.contains("/")
                || filename.contains("\\")
                || filename.contains("..")) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл не найден"
            );
        }

        Path directory;

        if (SUBMISSION_PREFIX.equals(expectedPrefix)) {
            directory = Paths.get("uploads", "assignments", "files")
                    .toAbsolutePath()
                    .normalize();
        } else {
            directory = Paths.get("uploads", "teacher-feedback")
                    .toAbsolutePath()
                    .normalize();
        }

        Path filePath = directory.resolve(filename)
                .normalize();

        if (!filePath.startsWith(directory)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл не найден"
            );
        }

        return filePath;
    }

    // Убираю управляющие символы из имени перед передачей браузеру.
    private String safeFilename(String filename) {
        String safe = Paths.get(filename)
                .getFileName()
                .toString()
                .replace("\r", "")
                .replace("\n", "");

        return safe.isBlank() ? "download" : safe;
    }
}
