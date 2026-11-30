package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Assignment;
import ru.edupath.entity.AssignmentSubmissionUpload;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.AssignmentSubmissionUploadRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AssignmentFileService;
import ru.edupath.service.AssignmentService;

import java.time.LocalDate;
import java.time.ZoneId;

// Принимаю файлы, которые ученик прикладывает к своему ответу.
@RestController
@RequestMapping("/api/assignments")
public class StudentSubmissionFileController {

    private final AssignmentService assignments;
    private final AssignmentFileService files;
    private final UserRepository users;
    private final UserCourseAccessRepository accesses;
    private final AssignmentSubmissionUploadRepository uploads;

    public StudentSubmissionFileController(
            AssignmentService assignments,
            AssignmentFileService files,
            UserRepository users,
            UserCourseAccessRepository accesses,
            AssignmentSubmissionUploadRepository uploads
    ) {
        this.assignments = assignments;
        this.files = files;
        this.users = users;
        this.accesses = accesses;
        this.uploads = uploads;
    }

    // Загружаю файл только для авторизованного ученика с доступом к курсу.
    @PostMapping(
            value = "/{assignmentId}/submission-file",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public UploadResponse upload(
            @PathVariable Long assignmentId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        Assignment assignment = assignments.getAssignmentById(assignmentId);

        checkRole(user);
        checkCourseAccess(user, assignment);

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выбери файл для загрузки"
            );
        }

        if (file.getSize() > 50L * 1024L * 1024L) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Размер файла не должен превышать 50 МБ"
            );
        }

        try {
            String fileUrl = files.uploadFile(file);
            String originalName = file.getOriginalFilename();
            String fileName = originalName == null || originalName.isBlank()
                    ? "uploaded-file"
                    : originalName;
            if (fileName.length() > 255) {
                fileName = fileName.substring(0, 255);
            }

            // Сохраняю владельца, задание и URL загруженного файла.
            uploads.save(new AssignmentSubmissionUpload(
                    user,
                    assignment,
                    fileUrl,
                    fileName
            ));

            return new UploadResponse(fileUrl, fileName);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }

    private User currentUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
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

    private void checkRole(User user) {
        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Прикреплять файлы к ответам может только ученик"
            );
        }
    }

    private void checkCourseAccess(User user, Assignment assignment) {
        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        if (assignment.getLesson() == null
                || assignment.getLesson().getCourse() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Задание не связано с курсом"
            );
        }

        UserCourseAccess access = accesses.findByUser_IdAndCourse_Id(
                        user.getId(),
                        assignment.getLesson().getCourse().getId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "У тебя нет доступа к этому курсу"
                ));

        LocalDate today = LocalDate.now(ZoneId.of("Europe/Moscow"));

        if (!access.isEnabled()
                || access.getAccessUntil() == null
                || access.getAccessUntil().isBefore(today)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Срок доступа к этому курсу закончился или доступ отключён"
            );
        }
    }

    public record UploadResponse(
            String fileUrl,
            String fileName
    ) {
    }
}