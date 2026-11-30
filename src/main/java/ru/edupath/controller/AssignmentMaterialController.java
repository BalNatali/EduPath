package ru.edupath.controller;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Assignment;
import ru.edupath.entity.AssignmentFile;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.AssignmentFileRepository;
import ru.edupath.repository.AssignmentRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.ZoneId;

// Организую защищённое скачивание файлов, приложенных к заданиям.
@RestController
@RequestMapping("/api/assignments")
public class AssignmentMaterialController {

    private final AssignmentRepository assignmentRepository;
    private final AssignmentFileRepository assignmentFileRepository;
    private final UserRepository userRepository;
    private final UserCourseAccessRepository accessRepository;

    public AssignmentMaterialController(
            AssignmentRepository assignmentRepository,
            AssignmentFileRepository assignmentFileRepository,
            UserRepository userRepository,
            UserCourseAccessRepository accessRepository
    ) {
        this.assignmentRepository = assignmentRepository;
        this.assignmentFileRepository = assignmentFileRepository;
        this.userRepository = userRepository;
        this.accessRepository = accessRepository;
    }

    // Скачиваю конкретное дополнительное вложение задания.
    @GetMapping("/{assignmentId}/files/{fileId}/download")
    public ResponseEntity<Resource> downloadAdditionalFile(
            @PathVariable Long assignmentId,
            @PathVariable Long fileId
    ) {
        Assignment assignment = findAssignment(assignmentId);

        AssignmentFile file = assignmentFileRepository.findById(fileId)
                .filter(item -> item.getAssignment() != null
                        && assignmentId.equals(item.getAssignment().getId()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Файл задания не найден"
                ));

        checkAccess(assignment);

        return createDownload(file.getFileUrl(), file.getFileName());
    }

    // Скачиваю старый одиночный файл, сохраняя совместимость с прежними заданиями.
    @GetMapping("/{assignmentId}/file/download")
    public ResponseEntity<Resource> downloadLegacyFile(
            @PathVariable Long assignmentId
    ) {
        Assignment assignment = findAssignment(assignmentId);

        checkAccess(assignment);

        if (assignment.getFileUrl() == null
                || assignment.getFileUrl().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл задания отсутствует"
            );
        }

        return createDownload(
                assignment.getFileUrl(),
                assignment.getFileName()
        );
    }

    // Получаю задание или возвращаю 404.
    private Assignment findAssignment(Long assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Задание не найдено"
                ));
    }

    // Проверяю авторизацию и право пользователя на материалы курса.
    private void checkAccess(Assignment assignment) {
        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Для скачивания файла войди в аккаунт"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        UserRole role = user.getRole();

        // Разрешаю администратору полный доступ к учебным материалам.
        if (role == UserRole.ADMIN) {
            return;
        }

        if (!role.canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Нет доступа к материалам этого задания"
            );
        }

        if (assignment.getLesson() == null
                || assignment.getLesson().getCourse() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Задание не связано с курсом"
            );
        }

        Long courseId = assignment.getLesson().getCourse().getId();

        UserCourseAccess access = accessRepository
                .findByUser_IdAndCourse_Id(user.getId(), courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Нет доступа к этому курсу"
                ));

        LocalDate today = LocalDate.now(ZoneId.of("Europe/Moscow"));

        if (!access.isEnabled()
                || access.getAccessUntil() == null
                || access.getAccessUntil().isBefore(today)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Срок доступа к курсу закончился или доступ отключён"
            );
        }
    }

    // Проверяю путь и возвращаю файл как вложение, а не как публичный URL.
    private ResponseEntity<Resource> createDownload(
            String fileUrl,
            String fileName
    ) {
        if (fileUrl == null || fileUrl.isBlank()
                || !(fileUrl.startsWith("/uploads/assignment-materials/")
                || fileUrl.startsWith("/uploads/assignments/files/"))) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл не найден"
            );
        }

        Path uploadsRoot = Paths.get("uploads")
                .toAbsolutePath()
                .normalize();

        Path filePath = Paths.get(fileUrl.substring(1))
                .toAbsolutePath()
                .normalize();

        if (!filePath.startsWith(uploadsRoot)
                || !Files.isRegularFile(filePath)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Файл не найден на сервере"
            );
        }

        String safeFileName = fileName == null || fileName.isBlank()
                ? filePath.getFileName().toString()
                : fileName;

        Resource resource = new FileSystemResource(filePath);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename(safeFileName, StandardCharsets.UTF_8)
                        .build()
        );

        return ResponseEntity.ok()
                .headers(headers)
                .body(resource);
    }
}
