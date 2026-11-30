
package ru.edupath.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.AnswerCheckRequest;
import ru.edupath.dto.AnswerCheckResponse;
import ru.edupath.entity.Assignment;
import ru.edupath.entity.AssignmentAttempt;
import ru.edupath.repository.AssignmentSubmissionUploadRepository;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.AssignmentAttemptRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Принимаю ответы, которые обязательно должен проверить преподаватель.
@Service
public class ManualReviewSubmissionService {

    private static final String REVIEW_MESSAGE =
            "Ответ принят и передан на проверку преподавателю. " +
                    "Ожидайте результат в течение одного рабочего дня.";

    private final AssignmentAttemptRepository attempts;
    private final AssignmentSubmissionUploadRepository submissionUploads;
    private final UserRepository users;
    private final UserCourseAccessRepository accesses;
    private final ObjectMapper objectMapper;
    private final GamificationService gamificationService;

    public ManualReviewSubmissionService(
                        AssignmentAttemptRepository attempts,
                        AssignmentSubmissionUploadRepository submissionUploads,
            UserRepository users,
            UserCourseAccessRepository accesses,
            ObjectMapper objectMapper,
            GamificationService gamificationService
    ) {
        this.attempts = attempts;
        this.submissionUploads = submissionUploads;
        this.users = users;
        this.accesses = accesses;
        this.objectMapper = objectMapper;
        this.gamificationService = gamificationService;
    }

    // Получаю ученика из текущей авторизации, не доверяя ID из браузера.
    private User currentStudent() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        User user = users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Отправлять ответы может только ученик"
            );
        }

        return user;
    }

    // Проверяю действующий доступ ученика к курсу перед приёмом работы.
    private void checkCourseAccess(User student, Assignment assignment) {
        if (student.getRole() == UserRole.ADMIN) {
            return;
        }

        if (assignment.getLesson() == null
                || assignment.getLesson().getCourse() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Задание не связано с доступным курсом"
            );
        }

        UserCourseAccess access = accesses.findByUser_IdAndCourse_Id(
                        student.getId(),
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

    // Сохраняю ответ в очередь преподавательской CRM со статусом «Новые».
    @Transactional
    public AnswerCheckResponse submit(
            Assignment assignment,
            AnswerCheckRequest request
    ) {
        User student = currentStudent();
        checkCourseAccess(student, assignment);

        String type = assignment.getAssignmentType() == null
                ? "TEXT"
                : assignment.getAssignmentType().trim().toUpperCase(Locale.ROOT);

        String submittedAnswer = switch (type) {
            case "TEXT", "ESSAY" -> requireText(
                    request.getAnswer(),
                    "Напиши ответ перед отправкой"
            );

            case "TEST" -> serialize(
                    requireSelectedOptions(request.getSelectedOptionIds())
            );

            case "MATCHING" -> serialize(
                    requireMatchingPairs(request.getMatchingPairs())
            );

            case "HANDWRITING" -> validateSubmissionUpload(
            requireText(
            request.getHandwritingImageUrl(),
            "Прикрепи изображение рукописного ответа"
            ),
            student,
            assignment
            );

            case "FILE_UPLOAD" -> validateSubmissionUpload(
            requireText(
            request.getAnswer(),
            "Прикрепи файл с выполненным заданием"
            ),
            student,
            assignment
            );

            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Неизвестный тип задания: " + type
            );
        };

        int maxAnswerLength = "ESSAY".equals(type) ? 100000 : 2000;
        if (submittedAnswer.length() > maxAnswerLength) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ответ слишком длинный. Максимум: " + maxAnswerLength + " символов"
            );
        }

        AssignmentAttempt attempt = new AssignmentAttempt(
                student,
                assignment,
                submittedAnswer,
                false
        );

        attempt.setReviewStatus("PENDING_REVIEW");
        attempts.save(attempt);
        // Засчитываю отправку работы как учебную активность.
        gamificationService.recordLearningActivity(student);

        AnswerCheckResponse response = new AnswerCheckResponse(
                false,
                REVIEW_MESSAGE,
                "PENDING_REVIEW",
                null,
                null
        );

        response.setManualReviewRequired(true);
        response.setAwaitingReview(true);

        return response;
    }

    // Проверяю, что файл загружен этим учеником именно для этого задания.
    private String validateSubmissionUpload(
            String fileUrl,
            User student,
            Assignment assignment
    ) {
        String requiredPrefix = "/uploads/assignments/files/";
        if (!fileUrl.startsWith(requiredPrefix)
                || fileUrl.length() == requiredPrefix.length()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Используй файл, загруженный через форму задания"
            );
        }

        if (!submissionUploads.existsByFileUrlAndUser_IdAndAssignment_Id(
                fileUrl,
                student.getId(),
                assignment.getId()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Этот файл не принадлежит тебе или загружен для другого задания"
            );
        }

        return fileUrl;
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    message
            );
        }

        return value.trim();
    }

    private List<Long> requireSelectedOptions(List<Long> values) {
        if (values == null || values.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выбери хотя бы один вариант ответа"
            );
        }

        return values.stream().distinct().toList();
    }

    private Map<String, String> requireMatchingPairs(
            Map<String, String> values
    ) {
        if (values == null || values.isEmpty()
                || values.entrySet().stream().anyMatch(entry ->
                entry.getKey() == null || entry.getKey().isBlank()
                        || entry.getValue() == null || entry.getValue().isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Заполни все соответствия перед отправкой"
            );
        }

        return values;
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Не удалось сохранить ответ"
            );
        }
    }
}
