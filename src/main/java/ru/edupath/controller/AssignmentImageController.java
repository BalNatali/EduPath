
package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import ru.edupath.entity.Assignment;
import ru.edupath.entity.AssignmentFile;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.User;
import ru.edupath.repository.AssignmentFileRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AssignmentFileService;
import ru.edupath.service.AssignmentImageService;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.service.AssignmentService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

// Организую загрузку, получение и удаление файлов и изображений заданий.
@RestController
@RequestMapping("/api/assignments")
public class AssignmentImageController {

    private final AssignmentImageService imageService;
    private final AssignmentFileService fileService;
    private final AssignmentService assignmentService;
    private final AssignmentFileRepository assignmentFileRepository;
    private final UserRepository userRepository;
    private final AdminPermissionService permissionService;

    // Подключаю сервисы и репозитории для работы с файлами заданий.
    public AssignmentImageController(
            AssignmentImageService imageService,
            AssignmentFileService fileService,
            AssignmentService assignmentService,
            AssignmentFileRepository assignmentFileRepository,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.imageService = imageService;
        this.fileService = fileService;
        this.assignmentService = assignmentService;
        this.assignmentFileRepository = assignmentFileRepository;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Получаю все дополнительные файлы выбранного задания.
    @GetMapping("/{assignmentId}/files")
    public ResponseEntity<?> getFiles(
            @PathVariable Long assignmentId
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();

        if (accessError != null) {
            return accessError;
        }

        assignmentService.getAssignmentById(assignmentId);

        List<Map<String, Object>> files = assignmentFileRepository
                .findAllByAssignment_IdOrderByCreatedAtAsc(assignmentId)
                .stream()
                .map(item -> Map.<String, Object>of(
                        "id", item.getId(),
                        "fileName", item.getFileName(),
                        "fileUrl", item.getFileUrl(),
                        "createdAt", item.getCreatedAt()
                ))
                .toList();

        return ResponseEntity.ok(files);
    }

    // Загружаю основное изображение задания.
    @PostMapping(
            value = "/{assignmentId}/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadImage(
            @PathVariable Long assignmentId,
            @RequestParam("file") MultipartFile file
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();

        if (accessError != null) {
            return accessError;
        }

        try {
            assignmentService.getAssignmentById(assignmentId);
            String imageUrl = imageService.uploadImage(file);
            assignmentService.updateAssignmentImage(assignmentId, imageUrl);

            return ResponseEntity.ok(
                    new AssignmentImageResponse(assignmentId, imageUrl)
            );
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", exception.getMessage())
            );
        }
    }

    // Загружаю дополнительное изображение варианта ответа или пары.
    @PostMapping(
            value = "/additional-image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadAdditionalImage(
            @RequestParam("file") MultipartFile file
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();

        if (accessError != null) {
            return accessError;
        }

        try {
            String imageUrl = imageService.uploadAdditionalImage(file);
            return ResponseEntity.ok(Map.of("imageUrl", imageUrl));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", exception.getMessage())
            );
        }
    }

    // Загружаю изображение для правильного ответа.
    @PostMapping(
            value = "/{assignmentId}/feedback-correct",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadCorrectFeedbackImage(
            @PathVariable Long assignmentId,
            @RequestParam("file") MultipartFile file
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();

        if (accessError != null) {
            return accessError;
        }

        try {
            assignmentService.getAssignmentById(assignmentId);
            String imageUrl = imageService.uploadAdditionalImage(file);

            assignmentService.updateCorrectFeedbackImage(
                    assignmentId,
                    imageUrl
            );

            return ResponseEntity.ok(Map.of("imageUrl", imageUrl));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", exception.getMessage())
            );
        }
    }

    // Загружаю изображение для неправильного ответа.
    @PostMapping(
            value = "/{assignmentId}/feedback-incorrect",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadIncorrectFeedbackImage(
            @PathVariable Long assignmentId,
            @RequestParam("file") MultipartFile file
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();

        if (accessError != null) {
            return accessError;
        }

        try {
            assignmentService.getAssignmentById(assignmentId);
            String imageUrl = imageService.uploadAdditionalImage(file);

            assignmentService.updateIncorrectFeedbackImage(
                    assignmentId,
                    imageUrl
            );

            return ResponseEntity.ok(Map.of("imageUrl", imageUrl));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", exception.getMessage())
            );
        }
    }

    // Добавляю новый файл, не заменяя ранее загруженные.
    @PostMapping(
            value = "/{assignmentId}/file",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadFile(
            @PathVariable Long assignmentId,
            @RequestParam("file") MultipartFile file
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();

        if (accessError != null) {
            return accessError;
        }

        Assignment assignment = assignmentService.getAssignmentById(assignmentId);

        String fileUrl = fileService.uploadMaterialFile(file);

        String originalName = file.getOriginalFilename();
        String fileName = originalName == null
                ? "Файл"
                : Paths.get(originalName).getFileName().toString();

        try {
            AssignmentFile assignmentFile = new AssignmentFile();
            assignmentFile.setAssignment(assignment);
            assignmentFile.setFileUrl(fileUrl);
            assignmentFile.setFileName(fileName);

            assignmentFile = assignmentFileRepository.save(assignmentFile);

            return ResponseEntity.status(HttpStatus.CREATED).body(
                    Map.of(
                            "id", assignmentFile.getId(),
                            "assignmentId", assignmentId,
                            "fileUrl", assignmentFile.getFileUrl(),
                            "fileName", assignmentFile.getFileName(),
                            "message", "Файл успешно загружен"
                    )
            );
        } catch (RuntimeException exception) {
            deletePhysicalFile(fileUrl);
            throw exception;
        }
    }

    // Удаляю конкретный дополнительный файл по его ID.
    @DeleteMapping("/{assignmentId}/files/{fileId}")
    public ResponseEntity<?> deleteAdditionalFile(
            @PathVariable Long assignmentId,
            @PathVariable Long fileId
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();
        if (accessError != null) {
            return accessError;
        }

        AssignmentFile assignmentFile = assignmentFileRepository
                .findById(fileId)
                .filter(item -> item.getAssignment().getId().equals(assignmentId))
                .orElse(null);

        if (assignmentFile == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("message", "Файл не найден")
            );
        }

        String fileUrl = assignmentFile.getFileUrl();

        // Удаляю физически только новые материалы заданий.
        Path filePath = resolvePath(
                fileUrl,
                "uploads/assignment-materials"
        );

        try {
            if (filePath != null) {
                Files.deleteIfExists(filePath);
            } else if (fileUrl == null
                    || !fileUrl.startsWith("/uploads/assignments/files/")) {
                return ResponseEntity.badRequest().body(
                        Map.of("message", "Некорректный путь к файлу")
                );
            }

            // У старых файлов удаляю только запись, сохраняя физический файл.
            assignmentFileRepository.delete(assignmentFile);

            return ResponseEntity.ok(
                    Map.of("message", "Файл удалён")
            );

        } catch (IOException exception) {
            return ResponseEntity.internalServerError().body(
                    Map.of("message", "Не удалось удалить файл")
            );
        }
    }

    // Удаляю прежнее основное изображение или старый одиночный файл.
    @DeleteMapping("/{assignmentId}/{fileType}")
    public ResponseEntity<?> deleteAssignmentFile(
            @PathVariable Long assignmentId,
            @PathVariable String fileType
    ) {
        ResponseEntity<?> accessError = checkAdminAccess();

        if (accessError != null) {
            return accessError;
        }

        Assignment assignment = assignmentService.getAssignmentById(assignmentId);

        String currentUrl;
        String expectedFolder;

        switch (fileType) {
            case "image" -> {
                currentUrl = assignment.getImageUrl();
                expectedFolder = "uploads/assignments";
            }
            case "file" -> {
                currentUrl = assignment.getFileUrl();
                expectedFolder = "uploads/assignments/files";
            }
            default -> {
                return ResponseEntity.badRequest().body(
                        Map.of("message", "Неизвестный тип файла")
                );
            }
        }

        if (currentUrl == null || currentUrl.isBlank()) {
            return ResponseEntity.ok(
                    Map.of("message", "Файл уже отсутствует")
            );
        }

        Path filePath = resolvePath(currentUrl, expectedFolder);

        if (filePath == null) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", "Некорректный путь к файлу")
            );
        }

        try {
            if ("image".equals(fileType)) {
                Files.deleteIfExists(filePath);
            }

            if ("image".equals(fileType)) {
                assignmentService.updateAssignmentImage(
                        assignmentId,
                        null
                );
            } else {
                assignmentService.updateAssignmentFile(
                        assignmentId,
                        null,
                        null
                );
            }

            return ResponseEntity.ok(
                    Map.of("message", "Файл удалён")
            );
        } catch (IOException exception) {
            return ResponseEntity.internalServerError().body(
                    Map.of("message", "Не удалось удалить файл")
            );
        }
    }

    // Проверяю, что загрузку и удаление выполняет администратор.
    private ResponseEntity<?> checkAdminAccess() {
        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    Map.of("message", "Войди в аккаунт администратора")
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    Map.of("message", "Войди в аккаунт администратора")
            );
        }

        if (!permissionService.effectivePermissions(user).contains(AdminPermission.MANAGE_ASSIGNMENTS)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    Map.of("message", "Загружать файлы может только администратор")
            );
        }

        return null;
    }

    // Проверяю путь к файлу перед удалением.
    private Path resolveAssignmentFilePath(String fileUrl) {
        return resolvePath(fileUrl, "uploads/assignment-materials");
    }

    private Path resolvePath(String fileUrl, String folder) {
        String expectedPrefix = "/" + folder + "/";

        if (fileUrl == null || !fileUrl.startsWith(expectedPrefix)) {
            return null;
        }

        Path uploadDirectory = Paths.get(folder)
                .toAbsolutePath()
                .normalize();

        Path filePath = Paths.get(fileUrl.substring(1))
                .toAbsolutePath()
                .normalize();

        return filePath.startsWith(uploadDirectory) ? filePath : null;
    }

    // Удаляю физический файл, если не удалось сохранить запись.
    private void deletePhysicalFile(String fileUrl) {
        Path filePath = resolveAssignmentFilePath(fileUrl);

        if (filePath == null) {
            return;
        }

        try {
            Files.deleteIfExists(filePath);
        } catch (IOException ignored) {
            // Сохраняю исходную ошибку сохранения записи.
        }
    }

    // Возвращаю адрес изображения задания.
    public record AssignmentImageResponse(
            Long assignmentId,
            String imageUrl
    ) {
    }
}
