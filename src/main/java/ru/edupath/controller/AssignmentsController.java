
package ru.edupath.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.security.core.Authentication;

import ru.edupath.dto.AnswerCheckRequest;
import ru.edupath.dto.AnswerCheckResponse;
import ru.edupath.dto.AssignmentAttemptResponse;
import ru.edupath.dto.AssignmentRequest;
import ru.edupath.dto.AssignmentResponse;
import ru.edupath.dto.AssignmentResponse.AssignmentFileResponse;

import ru.edupath.entity.Assignment;
import ru.edupath.repository.AssignmentFileRepository;
import ru.edupath.service.AssignmentService;
import ru.edupath.service.CourseAccessService;
import ru.edupath.service.ManualReviewSubmissionService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Создаю контроллер для получения заданий и проверки ответов ученика.
@RestController
@RequestMapping("/api")
public class AssignmentsController {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final AssignmentService assignmentService;
    private final ManualReviewSubmissionService manualReviewSubmissionService;
    private final AssignmentFileRepository assignmentFileRepository;
    private final CourseAccessService courseAccessService;

    // Подключаю сервисы проверки, проверку доступа к курсу и репозиторий дополнительных файлов.
    public AssignmentsController(
            AssignmentService assignmentService,
            ManualReviewSubmissionService manualReviewSubmissionService,
            AssignmentFileRepository assignmentFileRepository,
            CourseAccessService courseAccessService
    ) {
        this.assignmentService = assignmentService;
        this.manualReviewSubmissionService = manualReviewSubmissionService;
        this.assignmentFileRepository = assignmentFileRepository;
        this.courseAccessService = courseAccessService;
    }

    // Получаю все задания выбранного урока.
    @GetMapping("/lessons/{lessonId}/assignments")
    public List<AssignmentResponse> getAssignmentsByLesson(
            @PathVariable Long lessonId,
            Authentication authentication
    ) {
        // Проверяю доступ к курсу, чтобы задания не открывались по чужому идентификатору урока.
        courseAccessService.requireLessonAccess(lessonId, authentication);

        return assignmentService.getAssignmentsByLesson(lessonId)
                .stream()
                .map(assignment -> toResponse(assignment, false))
                .toList();
    }

    // Получаю задание по идентификатору.
    @GetMapping("/assignments/{assignmentId}")
    public AssignmentResponse getAssignmentById(
            @PathVariable Long assignmentId,
            Authentication authentication
    ) {
        Assignment assignment = assignmentService.getAssignmentById(assignmentId);

        // Проверяю доступ к курсу, которому принадлежит задание.
        courseAccessService.requireAssignmentAccess(assignment, authentication);

        return toResponse(assignment, false);
    }

    // Получаю полные настройки задания для административного редактора.
    // Этот адрес защищён правилом ADMIN в SecurityConfig.
    @GetMapping("/assignments/{assignmentId}/admin-details")
    public AssignmentResponse getAssignmentAdminDetails(
            @PathVariable Long assignmentId
    ) {
        Assignment assignment = assignmentService.getAssignmentById(assignmentId);
        AssignmentResponse response = toResponse(assignment, true);
        response.setOptionsJson(assignment.getOptionsJson());
        return response;
    }

    // Создаю задание с выбранным типом и настройками проверки.
    @PostMapping("/lessons/{lessonId}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse createAssignment(
            @PathVariable Long lessonId,
            @Valid @RequestBody AssignmentRequest request
    ) {
        Assignment assignment = assignmentService.createAssignment(
                lessonId,
                request.getTitle(),
                request.getDescription(),
                request.getCorrectAnswer(),
                request.getOrderNumber(),
                request.getAssignmentType(),
                request.getOptionsJson(),
                request.getPairsJson(),
                request.getManualReviewRequired(),
                request.getTeacherFeedback()
        );

        return toResponse(assignment, true);
    }

    // Изменяю задание и его настройки.
    @PutMapping("/assignments/{assignmentId}")
    public AssignmentResponse updateAssignment(
            @PathVariable Long assignmentId,
            @Valid @RequestBody AssignmentRequest request
    ) {
        Assignment assignment = assignmentService.updateAssignment(
                assignmentId,
                request.getTitle(),
                request.getDescription(),
                request.getCorrectAnswer(),
                request.getOrderNumber(),
                request.getAssignmentType(),
                request.getOptionsJson(),
                request.getPairsJson(),
                request.getManualReviewRequired(),
                request.getTeacherFeedback()
        );

        return toResponse(assignment, true);
    }

    // Удаляю задание через существующий сервис.
    @DeleteMapping("/assignments/{assignmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssignment(
            @PathVariable Long assignmentId
    ) {
        assignmentService.deleteAssignment(assignmentId);
    }

    // Направляю ответ либо на автоматическую, либо на ручную проверку.
    @PostMapping("/assignments/{assignmentId}/check")
    public AnswerCheckResponse checkAnswer(
            @PathVariable Long assignmentId,
            @Valid @RequestBody AnswerCheckRequest request
    ) {
        Assignment assignment = assignmentService.getAssignmentById(assignmentId);

        String type = assignment.getAssignmentType() == null
                ? "TEXT"
                : assignment.getAssignmentType()
                .trim()
                .toUpperCase(java.util.Locale.ROOT);

        boolean manualReview = Boolean.TRUE.equals(
                assignment.getManualReviewRequired()
        ) || java.util.Set.of(
                "ESSAY",
                "HANDWRITING",
                "FILE_UPLOAD"
        ).contains(type);

        if (manualReview) {
            return manualReviewSubmissionService.submit(assignment, request);
        }

        return assignmentService.checkAnswer(
                assignmentId,
                request.getAnswer(),
                request.getSelectedOptionIds(),
                request.getMatchingPairs(),
                request.getHandwritingImageUrl()
        );
    }

    // Получаю историю ответов текущего ученика.
    @GetMapping("/assignments/attempts/my")
    public List<AssignmentAttemptResponse> getMyAttempts() {
        return assignmentService.getMyAttempts();
    }

    // Получаю историю ответов ученика для родителя.
    @GetMapping("/assignments/children/{studentId}/attempts")
    public List<AssignmentAttemptResponse> getChildAttempts(
            @PathVariable Long studentId
    ) {
        return assignmentService.getChildAttempts(studentId);
    }

    // Возвращаю данные задания вместе со всеми файлами без правильного ответа.
    private AssignmentResponse toResponse(Assignment assignment, boolean includeAnswerKey) {
        AssignmentResponse response = new AssignmentResponse(
                assignment.getId(),
                assignment.getTitle(),
                assignment.getDescription(),
                assignment.getImageUrl(),
                assignment.getOrderNumber()
        );

        response.setLessonId(
                assignment.getLesson() == null
                        ? null
                        : assignment.getLesson().getId()
        );

        response.setCorrectFeedbackImageUrl(
                assignment.getCorrectFeedbackImageUrl()
        );

        response.setIncorrectFeedbackImageUrl(
                assignment.getIncorrectFeedbackImageUrl()
        );

        response.setAssignmentType(assignment.getAssignmentType());

        // Не раскрываю внутренний путь к старому файлу.
        response.setFileUrl(null);
        response.setFileName(assignment.getFileName());
        response.setDownloadUrl(
                assignment.getFileUrl() == null
                        || assignment.getFileUrl().isBlank()
                        ? null
                        : "/api/assignments/" + assignment.getId()
                        + "/file/download"
        );

        // Передаю отдельную защищённую ссылку для каждого вложения.
        response.setFiles(
                assignmentFileRepository
                        .findAllByAssignment_IdOrderByCreatedAtAsc(
                                assignment.getId()
                        )
                        .stream()
                        .map(file -> {
                            AssignmentFileResponse item =
                                    new AssignmentFileResponse(
                                            file.getId(),
                                            file.getFileName(),
                                            null,
                                            file.getCreatedAt()
                                    );

                            item.setDownloadUrl(
                                    "/api/assignments/" + assignment.getId()
                                    + "/files/" + file.getId() + "/download"
                            );

                            return item;
                        })
                        .toList()
        );

        response.setOptionsJson(
                sanitizeOptionsJson(assignment.getOptionsJson())
        );

        if (includeAnswerKey) {
            response.setPairsJson(assignment.getPairsJson());
        } else if ("MATCHING".equalsIgnoreCase(assignment.getAssignmentType())) {
            sanitizeMatchingData(assignment.getPairsJson(), response);
        } else {
            response.setPairsJson(null);
        }

        response.setManualReviewRequired(
                assignment.getManualReviewRequired()
        );

        response.setTeacherFeedback(
                assignment.getTeacherFeedback()
        );

        return response;
    }

    // Скрываю правильные связи и отдаю ученику только отдельные стороны задания.
    private void sanitizeMatchingData(String pairsJson, AssignmentResponse response) {
        if (pairsJson == null || pairsJson.isBlank()) {
            response.setPairsJson("[]");
            response.setRightOptionsJson("[]");
            return;
        }

        try {
            JsonNode root = objectMapper.readTree(pairsJson);
            JsonNode sourcePairs = root.isArray() ? root : root.path("pairs");
            ArrayNode leftItems = objectMapper.createArrayNode();
            List<ObjectNode> rightItems = new ArrayList<>();

            if (sourcePairs.isArray()) {
                for (JsonNode pair : sourcePairs) {
                    if (!pair.isObject()) {
                        continue;
                    }

                    String left = firstMatchingText(pair, "leftText", "left", "question");
                    String right = firstMatchingText(pair, "rightText", "right", "answer");
                    if (left.isBlank() || right.isBlank()) {
                        continue;
                    }

                    ObjectNode leftItem = objectMapper.createObjectNode();
                    leftItem.put("leftText", left);
                    copyFirstText(pair, leftItem, "leftImageUrl", "leftImageUrl", "leftImage");
                    leftItems.add(leftItem);

                    ObjectNode rightItem = objectMapper.createObjectNode();
                    rightItem.put("text", right);
                    copyFirstText(pair, rightItem, "imageUrl", "rightImageUrl", "rightImage");
                    rightItems.add(rightItem);

                    // Сохраняю дополнительные варианты, если редактор задал их для конкретной пары.
                    JsonNode localOptions = pair.has("options")
                            ? pair.path("options") : pair.path("rightOptions");
                    if (localOptions.isArray()) {
                        for (JsonNode option : localOptions) {
                            String optionText = option.isValueNode()
                                    ? option.asText("")
                                    : firstMatchingText(option, "text", "title", "value", "right");
                            if (optionText.isBlank()) {
                                continue;
                            }
                            ObjectNode publicOption = objectMapper.createObjectNode();
                            publicOption.put("text", optionText);
                            if (option.isObject()) {
                                copyFirstText(option, publicOption, "imageUrl", "imageUrl", "rightImageUrl");
                            }
                            rightItems.add(publicOption);
                        }
                    }
                }
            } else if (root.isObject()) {
                root.fields().forEachRemaining(entry -> {
                    if (entry.getValue().isTextual()) {
                        ObjectNode leftItem = objectMapper.createObjectNode();
                        leftItem.put("leftText", entry.getKey());
                        leftItems.add(leftItem);
                        ObjectNode rightItem = objectMapper.createObjectNode();
                        rightItem.put("text", entry.getValue().asText());
                        rightItems.add(rightItem);
                    }
                });
            }

            Collections.shuffle(rightItems);
            ArrayNode shuffledOptions = objectMapper.createArrayNode();
            List<String> seenOptions = new ArrayList<>();
            for (ObjectNode option : rightItems) {
                String key = option.path("text").asText("")
                        + "|" + option.path("imageUrl").asText("");
                if (!seenOptions.contains(key)) {
                    seenOptions.add(key);
                    shuffledOptions.add(option);
                }
            }
            response.setPairsJson(objectMapper.writeValueAsString(leftItems));
            response.setRightOptionsJson(objectMapper.writeValueAsString(shuffledOptions));
        } catch (Exception exception) {
            // При некорректной конфигурации не раскрываю исходный ключ ответов.
            response.setPairsJson("[]");
            response.setRightOptionsJson("[]");
        }
    }

    // Получаю первое непустое текстовое поле из поддерживаемых форматов пары.
    private String firstMatchingText(JsonNode node, String... fieldNames) {
        for (String fieldName : fieldNames) {
            JsonNode value = node.path(fieldName);
            if (value.isValueNode() && !value.isNull()) {
                String text = value.asText("").trim();
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return "";
    }

    // Копирую только публичное изображение элемента, не перенося остальные поля пары.
    private void copyFirstText(
            JsonNode source,
            ObjectNode target,
            String targetField,
            String... sourceFields
    ) {
        String value = firstMatchingText(source, sourceFields);
        if (!value.isBlank()) {
            target.put(targetField, value);
        }
    }

    // Убираю признаки правильных ответов из вариантов, которые получает клиент.
    private String sanitizeOptionsJson(String optionsJson) {
        if (optionsJson == null || optionsJson.isBlank()) {
            return optionsJson;
        }

        try {
            JsonNode root = objectMapper.readTree(optionsJson);
            JsonNode options = root.isArray()
                    ? root
                    : root.path("options");

            if (options instanceof ArrayNode array) {
                for (JsonNode option : array) {
                    if (option instanceof ObjectNode object) {
                        object.remove("correct");
                        object.remove("isCorrect");
                    }
                }
            }

            return objectMapper.writeValueAsString(root);
        } catch (Exception exception) {
            return "[]";
        }
    }
}
