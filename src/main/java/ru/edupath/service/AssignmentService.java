
package ru.edupath.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.ZoneId;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.dto.AnswerCheckResponse;
import ru.edupath.dto.AssignmentAttemptResponse;
import ru.edupath.entity.Assignment;
import ru.edupath.entity.AssignmentAttempt;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.exception.AssignmentNotFoundException;
import ru.edupath.exception.AssignmentOrderAlreadyExistsException;
import ru.edupath.exception.LessonNotFoundException;
import ru.edupath.repository.AssignmentAttemptRepository;
import ru.edupath.repository.AssignmentRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.repository.UserCourseAccessRepository;

// Создаю сервис для заданий, проверки ответов и рекомендаций ученику.
@Service
public class AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final LessonRepository lessonRepository;
    private final AssignmentAttemptRepository attemptRepository;
    private final UserRepository userRepository;
    private final UserCourseAccessRepository accessRepository;
    private final GamificationService gamificationService;
    private final LearningDataCleanupService cleanupService;

    private final AdaptiveScheduleService adaptiveScheduleService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Подключаю репозитории и сервисы для работы с заданиями.
    public AssignmentService(
            AssignmentRepository assignmentRepository,
            LessonRepository lessonRepository,
            AssignmentAttemptRepository attemptRepository,
            UserRepository userRepository,
            UserCourseAccessRepository accessRepository,
            GamificationService gamificationService,
            LearningDataCleanupService cleanupService,
            AdaptiveScheduleService adaptiveScheduleService
    ) {
        this.assignmentRepository = assignmentRepository;
        this.lessonRepository = lessonRepository;
        this.attemptRepository = attemptRepository;
        this.userRepository = userRepository;
        this.accessRepository = accessRepository;
        this.gamificationService = gamificationService;
        this.cleanupService = cleanupService;
        this.adaptiveScheduleService = adaptiveScheduleService;
    }

    // Получаю все задания урока в установленном порядке.
    @Transactional(readOnly = true)
    public List<Assignment> getAssignmentsByLesson(Long lessonId) {
        if (!lessonRepository.existsById(lessonId)) {
            throw new LessonNotFoundException(lessonId);
        }

        return assignmentRepository.findByLessonIdOrderByOrderNumberAsc(lessonId);
    }

    // Получаю задание по идентификатору.
    @Transactional(readOnly = true)
    public Assignment getAssignmentById(Long assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new AssignmentNotFoundException(assignmentId));
    }

    // Определяю текущего авторизованного пользователя.
    private User getCurrentUser() {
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

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));
    }

    // Проверяю, что пользователь может отправлять ответы от своего имени.
    private User getCurrentStudent() {
        User user = getCurrentUser();

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Отправлять ответы может ученик или администратор в своём кабинете"
            );
        }

        return user;
    }

    // Проверяю действующий доступ пользователя к курсу задания.
    private void ensureActiveCourseAccess(User user, Assignment assignment) {
        Lesson lesson = assignment.getLesson();

        if (lesson == null || lesson.getCourse() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Задание не связано с доступным курсом"
            );
        }

        LocalDate today = LocalDate.now(ZoneId.of("Europe/Moscow"));

        UserCourseAccess access = accessRepository
                .findByUser_IdAndCourse_Id(
                        user.getId(),
                        lesson.getCourse().getId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "У тебя нет доступа к этому курсу"
                ));

        if (!access.isEnabled()
                || access.getAccessUntil() == null
                || access.getAccessUntil().isBefore(today)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Срок доступа к этому курсу закончился или доступ отключён"
            );
        }
    }

    // Проверяю, что историю ребёнка просматривает родитель.
    private User getCurrentParent() {
        User user = getCurrentUser();

        if (user.getRole() != UserRole.PARENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Просматривать историю ребёнка может только родитель"
            );
        }

        return user;
    }

    // Нормализую ответ, чтобы не учитывать регистр и лишние пробелы.
    private String normalizeAnswer(String answer) {
        if (answer == null) {
            return "";
        }

        return answer.trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    // Проверяю ответ выбранного типа и сохраняю попытку пользователя.
    @Transactional
    public AnswerCheckResponse checkAnswer(
            Long assignmentId,
            String answer,
            List<Long> selectedOptionIds,
            Map<String, String> matchingPairs,
            String handwritingImageUrl
    ) {
        User student = getCurrentStudent();
        Assignment assignment = getAssignmentById(assignmentId);

        // Проверяю доступ к курсу до сохранения попытки.
        ensureActiveCourseAccess(student, assignment);

        String type = assignment.getAssignmentType() == null
                ? "TEXT"
                : assignment.getAssignmentType().trim().toUpperCase(Locale.ROOT);

        boolean correct;
        String submittedAnswer;
        boolean awaitingReview = false;

        switch (type) {
            case "TEXT" -> {
                String normalizedAnswer = normalizeAnswer(answer);

                correct = assignment.getCorrectAnswers().stream()
                        .map(this::normalizeAnswer)
                        .anyMatch(variant ->
                                !variant.isEmpty()
                                        && variant.equals(normalizedAnswer)
                        );

                submittedAnswer = answer == null ? "" : answer.trim();
            }

            case "TEST" -> {
                correct = checkTestAnswer(assignment, selectedOptionIds);
                submittedAnswer = serializeAnswer(selectedOptionIds);
            }

            case "MATCHING" -> {
                correct = checkMatchingAnswer(assignment, matchingPairs);
                submittedAnswer = serializeAnswer(matchingPairs);
            }

            case "HANDWRITING" -> {
                if (handwritingImageUrl == null || handwritingImageUrl.isBlank()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Прикрепи изображение рукописного ответа"
                    );
                }

                submittedAnswer = handwritingImageUrl.trim();
                correct = false;
                awaitingReview = true;
            }

            case "ESSAY" -> {
                if (answer == null || answer.isBlank()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Напиши ответ перед отправкой"
                    );
                }

                submittedAnswer = answer.trim();
                correct = false;
                awaitingReview = true;
            }

            case "FILE_UPLOAD" -> {
                if (answer == null || answer.isBlank()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Прикрепи файл с выполненным заданием"
                    );
                }

                submittedAnswer = answer.trim();
                correct = false;
                awaitingReview = true;
            }

            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Неизвестный тип задания: " + type
            );
        }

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
                correct
        );

        if (awaitingReview) {
            attempt.setReviewStatus("PENDING_REVIEW");
        }

        attemptRepository.save(attempt);


        if (!awaitingReview) {
            adaptiveScheduleService.rebuildIfConfigured(student);
        }
        // Засчитываю отправку ответа как учебную активность без начисления XP.
        gamificationService.recordLearningActivity(student);

        if (awaitingReview) {
            AnswerCheckResponse response = new AnswerCheckResponse(
                    false,
                    "Ответ отправлен и ожидает проверки преподавателем.",
                    "PENDING_REVIEW",
                    null,
                    null
            );

            response.setManualReviewRequired(true);
            response.setAwaitingReview(true);

            return response;
        }

        return buildRecommendation(student, assignment, correct);
    }

    // Проверяю выбранные идентификаторы вариантов теста по настройкам задания.
    private boolean checkTestAnswer(
            Assignment assignment,
            List<Long> selectedOptionIds
    ) {
        if (selectedOptionIds == null || selectedOptionIds.isEmpty()) {
            return false;
        }

        JsonNode root = parseJson(assignment.getOptionsJson());
        JsonNode options = root.isArray() ? root : root.path("options");

        if (!options.isArray()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Не удалось прочитать варианты теста"
            );
        }

        List<Long> correctIds = new ArrayList<>();

        for (JsonNode option : options) {
            boolean isCorrect = option.path("correct").asBoolean(false)
                    || option.path("isCorrect").asBoolean(false);

            JsonNode idNode = option.path("id");

            if (isCorrect && idNode.canConvertToLong()) {
                correctIds.add(idNode.asLong());
            }
        }

        if (correctIds.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "В настройках теста не указаны правильные варианты"
            );
        }

        List<Long> submittedIds = selectedOptionIds.stream()
                .distinct()
                .sorted()
                .toList();

        List<Long> expectedIds = correctIds.stream()
                .distinct()
                .sorted()
                .toList();

        return submittedIds.equals(expectedIds);
    }

    // Проверяю пары пользователя по сохранённым правильным соответствиям.
    private boolean checkMatchingAnswer(
            Assignment assignment,
            Map<String, String> matchingPairs
    ) {
        if (matchingPairs == null || matchingPairs.isEmpty()) {
            return false;
        }

        JsonNode root = parseJson(assignment.getPairsJson());
        JsonNode pairs = root.isArray() ? root : root.path("pairs");

        if (pairs.isArray()) {
            Map<String, String> expected = new LinkedHashMap<>();

            for (JsonNode pair : pairs) {
                String left = firstText(pair, "left", "leftText", "question");
                String right = firstText(pair, "right", "rightText", "answer");

                if (!left.isBlank() && !right.isBlank()) {
                    expected.put(left, right);
                }
            }

            return compareMatchingPairs(expected, matchingPairs);
        }

        if (root.isObject()) {
            Map<String, String> expected = new LinkedHashMap<>();

            root.fields().forEachRemaining(entry -> {
                if (entry.getValue().isTextual()) {
                    expected.put(entry.getKey(), entry.getValue().asText());
                }
            });

            if (!expected.isEmpty()) {
                return compareMatchingPairs(expected, matchingPairs);
            }
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Не удалось прочитать пары для задания"
        );
    }

    // Получаю первое заполненное текстовое поле пары.
    private String firstText(JsonNode node, String... fieldNames) {
        for (String fieldName : fieldNames) {
            JsonNode value = node.path(fieldName);

            if (value.isTextual() && !value.asText().isBlank()) {
                return value.asText();
            }
        }

        return "";
    }

    // Сравниваю все пары без учёта регистра и лишних пробелов.
    private boolean compareMatchingPairs(
            Map<String, String> expected,
            Map<String, String> submitted
    ) {
        if (expected.size() != submitted.size()) {
            return false;
        }

        for (Map.Entry<String, String> entry : expected.entrySet()) {
            String submittedValue = submitted.get(entry.getKey());

            if (submittedValue == null
                    || !normalizeAnswer(entry.getValue())
                    .equals(normalizeAnswer(submittedValue))) {
                return false;
            }
        }

        return true;
    }

    // Разбираю JSON с настройками задания.
    private JsonNode parseJson(String json) {
        if (json == null || json.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Для задания не заполнены настройки проверки"
            );
        }

        try {
            return objectMapper.readTree(json);
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Настройки задания содержат некорректный JSON"
            );
        }
    }

    // Сохраняю отправленный ответ в строковом формате для истории попыток.
    private String serializeAnswer(Object answer) {
        if (answer == null) {
            return "";
        }

        try {
            return objectMapper.writeValueAsString(answer);
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Не удалось сохранить ответ"
            );
        }
    }

    // Анализирую ответы пользователя и выбираю следующую рекомендацию.
    private AnswerCheckResponse buildRecommendation(
            User student,
            Assignment assignment,
            boolean correct
    ) {
        Lesson lesson = assignment.getLesson();

        List<AssignmentAttempt> lessonAttempts =
                attemptRepository
                        .findAllByUser_IdOrderByAttemptedAtDesc(student.getId())
                        .stream()
                        .filter(attempt -> attempt.getAssignment()
                                .getLesson().getId().equals(lesson.getId()))
                        .toList();

        List<Assignment> assignments =
                assignmentRepository
                        .findByLessonIdOrderByOrderNumberAsc(lesson.getId());

        int totalAssignments = assignments.size();

        int completedAssignments = (int) assignments.stream()
                .filter(item -> lessonAttempts.stream()
                        .anyMatch(attempt -> attempt.getAssignment()
                                .getId().equals(item.getId())
                                && attempt.isCorrect()))
                .count();

        Assignment nextAssignment = assignments.stream()
                .filter(item -> item.getOrderNumber() > assignment.getOrderNumber())
                .findFirst()
                .orElse(null);

        // Проверяю три последние попытки в рамках урока.
        boolean threeRecentWrong = lessonAttempts.size() >= 3
                && lessonAttempts.subList(0, 3).stream()
                .noneMatch(AssignmentAttempt::isCorrect);

        if (threeRecentWrong) {
            return new AnswerCheckResponse(
                    correct,
                    "Похоже, эта тема пока даётся непросто. Попробуй ещё раз внимательно изучить материал урока.",
                    "REPEAT",
                    null,
                    null
            );
        }

        if (!correct) {
            return new AnswerCheckResponse(
                    false,
                    "Не совсем верно. Перечитай условие и попробуй ещё раз — ошибки помогают учиться!",
                    "PRACTICE",
                    null,
                    null
            );
        }

        if (nextAssignment != null) {
            return new AnswerCheckResponse(
                    true,
                    "Верно! Продолжай — впереди следующее задание.",
                    "CONTINUE",
                    null,
                    null
            );
        }

        if (totalAssignments > 0 && completedAssignments == totalAssignments) {
            List<Lesson> courseLessons =
                    lessonRepository.findAllByCourse_IdOrderByOrderNumberAsc(
                            lesson.getCourse().getId()
                    );

            Lesson nextLesson = courseLessons.stream()
                    .filter(item -> item.getOrderNumber() > lesson.getOrderNumber())
                    .findFirst()
                    .orElse(null);

            if (nextLesson != null) {
                return new AnswerCheckResponse(
                        true,
                        "Отличная работа! Ты справился с заданиями урока. Можно переходить к следующему уроку.",
                        "NEXT_LESSON",
                        nextLesson.getId(),
                        nextLesson.getTitle()
                );
            }

            return new AnswerCheckResponse(
                    true,
                    "Поздравляю! Ты выполнил все задания этого урока и дошёл до конца курса.",
                    "COURSE_COMPLETED",
                    null,
                    null
            );
        }

        return new AnswerCheckResponse(
                true,
                "Правильно! Продолжай выполнять задания урока.",
                "CONTINUE",
                null,
                null
        );
    }

    // Получаю историю попыток текущего пользователя.
    @Transactional(readOnly = true)
    public List<AssignmentAttemptResponse> getMyAttempts() {
        User student = getCurrentStudent();

        return attemptRepository
                .findAllByUser_IdOrderByAttemptedAtDesc(student.getId())
                .stream()
                .map(this::toAttemptResponse)
                .toList();
    }

    // Получаю историю только того ребёнка, который связан с текущим родителем.
    @Transactional(readOnly = true)
    public List<AssignmentAttemptResponse> getChildAttempts(Long studentId) {
        User parent = getCurrentParent();

        User student = userRepository.findById(studentId)
                .filter(user -> user.getRole() == UserRole.STUDENT)
                .filter(user -> user.getParent() != null)
                .filter(user -> user.getParent().getId().equals(parent.getId()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ученик не найден"
                ));

        return attemptRepository
                .findAllByUser_IdOrderByAttemptedAtDesc(student.getId())
                .stream()
                .map(this::toAttemptResponse)
                .toList();
    }

    // Формирую данные об одной попытке пользователя и результате проверки преподавателем.
    private AssignmentAttemptResponse toAttemptResponse(AssignmentAttempt attempt) {
        Assignment assignment = attempt.getAssignment();
        Lesson lesson = assignment.getLesson();
        var course = lesson.getCourse();

        String subject = course == null ? null : course.getTitle();
        String direction = course == null || course.getSection() == null
                ? null
                : course.getSection().getName();

        return new AssignmentAttemptResponse(
                attempt.getId(),
                assignment.getId(),
                assignment.getTitle(),
                lesson.getId(),
                lesson.getTitle(),
                attempt.getSubmittedAnswer(),
                attempt.isCorrect(),
                attempt.getAttemptedAt(),
                attempt.getReviewStatus(),
                attempt.getTeacherComment(),
                attempt.getTeacherGrade(),
                attempt.getReviewedAt(),
                attempt.getReviewedBy(),
                attempt.getUser().getId(),
                attempt.getUser().getFullName(),
                subject,
                direction,
                assignment.getFileUrl(),
                assignment.getFileName(),
                attempt.getTeacherFileUrl(),
                attempt.getTeacherFileName(),
                assignment.getAssignmentType()
        );
    }

    // Создаю задание выбранного типа и сохраняю настройки преподавателя.
    @Transactional
    public Assignment createAssignment(
            Long lessonId,
            String title,
            String description,
            String correctAnswer,
            Integer orderNumber,
            String assignmentType,
            String optionsJson,
            String pairsJson,
            Boolean manualReviewRequired,
            String teacherFeedback
    ) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new LessonNotFoundException(lessonId));

        if (assignmentRepository.existsByLessonIdAndOrderNumber(lessonId, orderNumber)) {
            throw new AssignmentOrderAlreadyExistsException(lessonId, orderNumber);
        }

        String type = normalizeAssignmentType(assignmentType);

        if ("TEST".equals(type)) {
            optionsJson = normalizeTestOptions(optionsJson);
        }

        validateAssignmentData(type, correctAnswer, optionsJson, pairsJson);

        Assignment assignment = new Assignment(
                title,
                description,
                correctAnswer == null ? "" : correctAnswer,
                orderNumber,
                lesson
        );

        assignment.setAssignmentType(type);
        assignment.setOptionsJson(optionsJson);
        assignment.setPairsJson(pairsJson);

        // Сохраняю, нужна ли ручная проверка ответа преподавателем.
        assignment.setManualReviewRequired(
                manualReviewRequired != null && manualReviewRequired
        );

        // Сохраняю комментарий или инструкцию преподавателя к заданию.
        assignment.setTeacherFeedback(teacherFeedback);

        return assignmentRepository.save(assignment);
    }

    // Обновляю существующее задание и сохраняю настройки преподавателя.
    @Transactional
    public Assignment updateAssignment(
            Long assignmentId,
            String title,
            String description,
            String correctAnswer,
            Integer orderNumber,
            String assignmentType,
            String optionsJson,
            String pairsJson,
            Boolean manualReviewRequired,
            String teacherFeedback
    ) {
        Assignment assignment = getAssignmentById(assignmentId);

        boolean orderUsed = assignmentRepository.existsByLessonIdAndOrderNumber(
                assignment.getLesson().getId(),
                orderNumber
        );

        if (orderUsed && !assignment.getOrderNumber().equals(orderNumber)) {
            throw new AssignmentOrderAlreadyExistsException(
                    assignment.getLesson().getId(),
                    orderNumber
            );
        }

        String type = normalizeAssignmentType(assignmentType);

        if ("TEST".equals(type)) {
            optionsJson = normalizeTestOptions(optionsJson);
        }

        validateAssignmentData(type, correctAnswer, optionsJson, pairsJson);

        assignment.setTitle(title);
        assignment.setDescription(description);
        assignment.setCorrectAnswer(correctAnswer == null ? "" : correctAnswer);
        assignment.setOrderNumber(orderNumber);
        assignment.setAssignmentType(type);
        assignment.setOptionsJson(optionsJson);
        assignment.setPairsJson(pairsJson);

        // Обновляю настройку ручной проверки ответа.
        assignment.setManualReviewRequired(
                manualReviewRequired != null && manualReviewRequired
        );

        // Обновляю комментарий или инструкцию преподавателя.
        assignment.setTeacherFeedback(teacherFeedback);

        return assignmentRepository.save(assignment);
    }

    // Проверяю, что получен один из поддерживаемых типов задания.
    private String normalizeAssignmentType(String assignmentType) {
        if (assignmentType == null || assignmentType.isBlank()) {
            return "TEXT";
        }

        String type = assignmentType.trim().toUpperCase(Locale.ROOT);

        if (!List.of(
                "TEXT",
                "TEST",
                "MATCHING",
                "HANDWRITING",
                "ESSAY",
                "FILE_UPLOAD"
        ).contains(type)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Неизвестный тип задания: " + type
            );
        }

        return type;
    }

    // Нормализую варианты теста, назначая каждому варианту стабильный идентификатор.
    private String normalizeTestOptions(String optionsJson) {
        if (optionsJson == null || optionsJson.isBlank()) {
            return optionsJson;
        }

        try {
            JsonNode root = objectMapper.readTree(optionsJson);
            ArrayNode options;

            if (root.isArray()) {
                options = (ArrayNode) root;
            } else if (root.isObject() && root.path("options").isArray()) {
                options = (ArrayNode) root.path("options");
            } else {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Варианты теста должны быть массивом или объектом с массивом options"
                );
            }

            long nextId = 1L;

            for (JsonNode option : options) {
                if (!option.isObject()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Каждый вариант теста должен быть объектом"
                    );
                }

                ObjectNode optionObject = (ObjectNode) option;
                JsonNode idNode = optionObject.get("id");

                if (idNode == null
                        || !idNode.canConvertToLong()
                        || idNode.asLong() <= 0) {
                    optionObject.put("id", nextId);
                }

                nextId = Math.max(
                        nextId + 1,
                        optionObject.path("id").asLong() + 1
                );
            }

            return objectMapper.writeValueAsString(root);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Не удалось обработать варианты теста"
            );
        }
    }

    // Проверяю наличие данных, необходимых для выбранного типа задания.
    private void validateAssignmentData(
            String type,
            String correctAnswer,
            String optionsJson,
            String pairsJson
    ) {
        if ("TEXT".equals(type)
                && (correctAnswer == null || correctAnswer.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Для текстового задания укажи правильный ответ"
            );
        }

        if ("TEST".equals(type)
                && (optionsJson == null || optionsJson.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Для теста добавь варианты ответов"
            );
        }

        if ("MATCHING".equals(type)
                && (pairsJson == null || pairsJson.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Для задания на сопоставление добавь пары"
            );
        }
    }

    // Удаляю задание вместе с историей ответов, файлами и записями расписания.
    public void deleteAssignment(Long assignmentId) {
        getAssignmentById(assignmentId);
        cleanupService.deleteAssignment(assignmentId);
    }

    // Сохраняю путь к изображению у выбранного задания.
    @Transactional
    public Assignment updateAssignmentImage(Long assignmentId, String imageUrl) {
        Assignment assignment = getAssignmentById(assignmentId);
        assignment.setImageUrl(imageUrl);

        return assignmentRepository.save(assignment);
    }

    // Сохраняю изображение, которое показываю после правильного ответа.
    @Transactional
    public Assignment updateCorrectFeedbackImage(Long assignmentId, String imageUrl) {
        Assignment assignment = getAssignmentById(assignmentId);
        assignment.setCorrectFeedbackImageUrl(imageUrl);

        return assignmentRepository.save(assignment);
    }

    // Сохраняю изображение, которое показываю после неправильного ответа.
    @Transactional
    public Assignment updateIncorrectFeedbackImage(Long assignmentId, String imageUrl) {
        Assignment assignment = getAssignmentById(assignmentId);
        assignment.setIncorrectFeedbackImageUrl(imageUrl);

        return assignmentRepository.save(assignment);
    }

    // Сохраняю путь и исходное имя файла, прикреплённого к заданию.
    @Transactional
    public Assignment updateAssignmentFile(
            Long assignmentId,
            String fileUrl,
            String fileName
    ) {
        Assignment assignment = getAssignmentById(assignmentId);
        assignment.setFileUrl(fileUrl);
        assignment.setFileName(fileName);

        return assignmentRepository.save(assignment);
    }
}
