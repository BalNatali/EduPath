package ru.edupath.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.AdminDiagnosticDto;
import ru.edupath.dto.DiagnosticResultResponse;
import ru.edupath.dto.DiagnosticTestOptionResponse;
import ru.edupath.entity.Course;
import ru.edupath.entity.CourseSection;
import ru.edupath.entity.DiagnosticResult;
import ru.edupath.entity.DiagnosticTest;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.CourseSectionRepository;
import ru.edupath.repository.DiagnosticResultRepository;
import ru.edupath.repository.DiagnosticTestRepository;
import ru.edupath.repository.UserRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DiagnosticService {

    private final DiagnosticResultRepository diagnosticResultRepository;
    private final UserRepository userRepository;
    private final CourseSectionRepository courseSectionRepository;
    private final CourseRepository courseRepository;
    private final DiagnosticTestRepository diagnosticTestRepository;
    private final ObjectMapper objectMapper;

    public DiagnosticService(
            DiagnosticResultRepository diagnosticResultRepository,
            UserRepository userRepository,
            CourseSectionRepository courseSectionRepository,
            CourseRepository courseRepository,
            DiagnosticTestRepository diagnosticTestRepository,
            ObjectMapper objectMapper
    ) {
        this.diagnosticResultRepository = diagnosticResultRepository;
        this.userRepository = userRepository;
        this.courseSectionRepository = courseSectionRepository;
        this.courseRepository = courseRepository;
        this.diagnosticTestRepository = diagnosticTestRepository;
        this.objectMapper = objectMapper;
    }

    // Получаю текущего авторизованного ученика.
    private User getCurrentStudent() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо авторизоваться"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Диагностика доступна только ученикам"
            );
        }

        return user;
    }

    // Получаю выбранный учеником активный тест.
    private DiagnosticTest getActiveTest(Long testId, Long sectionId) {
        if (testId != null) {
            DiagnosticTest test = diagnosticTestRepository.findById(testId)
                    .filter(DiagnosticTest::isActive)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Выбранная диагностика не найдена или отключена"
                    ));

            if (sectionId != null
                    && !sectionId.equals(test.getSection().getId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Выбранная диагностика не относится к этому направлению"
                );
            }

            return test;
        }

        if (sectionId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выберите конкретную диагностику"
            );
        }

        List<DiagnosticTest> available =
                diagnosticTestRepository
                        .findAllBySection_IdAndActiveTrueOrderByIdAsc(sectionId);

        if (available.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Для выбранного направления нет активных диагностик"
            );
        }

        if (available.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "В этом направлении несколько тестов. Выберите конкретную диагностику"
            );
        }

        return available.get(0);
    }

    // Показываю ученику список активных тестов выбранного направления.
    @Transactional(readOnly = true)
    public List<DiagnosticTestOptionResponse> getAvailableTests(Long sectionId) {
        getCurrentStudent();

        if (sectionId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Необходимо выбрать направление обучения"
            );
        }

        return diagnosticTestRepository
                .findAllBySection_IdAndActiveTrueOrderByIdAsc(sectionId)
                .stream()
                .map(test -> new DiagnosticTestOptionResponse(
                        test.getId(),
                        test.getTitle()
                ))
                .toList();
    }

    // Загружаю вопросы из настроек конструктора.
    private List<AdminDiagnosticDto.QuestionDto> getActiveQuestions(
            DiagnosticTest test
    ) {
        try {
            List<AdminDiagnosticDto.QuestionDto> questions =
                    objectMapper.readValue(
                            test.getQuestionsJson(),
                            new TypeReference<>() {}
                    );

            if (questions == null) {
                return List.of();
            }

            return questions.stream()
                    .filter(question -> question != null && question.active())
                    .sorted(Comparator.comparing(
                            question -> question.sortOrder() == null
                                    ? Integer.MAX_VALUE
                                    : question.sortOrder()
                    ))
                    .toList();

        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Не удалось прочитать вопросы входной диагностики",
                    exception
            );
        }
    }

    // Передаю ученику только активные вопросы без правильных ответов.
    @Transactional(readOnly = true)
    public List<DiagnosticQuestionService.PublicQuestion> getQuestions(
            Long testId,
            Long sectionId
    ) {
        getCurrentStudent();

        DiagnosticTest test = getActiveTest(testId, sectionId);
        List<AdminDiagnosticDto.QuestionDto> questions =
                getActiveQuestions(test);

        if (questions.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "В диагностике пока нет активных вопросов"
            );
        }

        return questions.stream()
                .map(question -> new DiagnosticQuestionService.PublicQuestion(
                        question.id(),
                        question.topic(),
                        question.text(),
                        question.options()
                ))
                .toList();
    }

    // Определяю уровень по порогам, заданным администратором.
    private String determineKnowledgeLevel(
            int scorePercent,
            DiagnosticTest test
    ) {
        if (scorePercent <= test.getBeginnerMaxPercent()) {
            return "BEGINNER";
        }

        if (scorePercent <= test.getIntermediateMaxPercent()) {
            return "INTERMEDIATE";
        }

        return "ADVANCED";
    }

    // Подбираю курсы по разделу, возрасту и уровню знаний ученика.
    private List<Course> getRecommendedCourses(
            DiagnosticTest test,
            String level,
            Integer age
    ) {
        return courseRepository.findAll().stream()
                .filter(course -> course.getSection() != null
                        && test.getSection() != null
                        && course.getSection().getId().equals(
                                test.getSection().getId()
                        ))
                .filter(course ->
                        (course.getKnowledgeLevels() != null
                                && course.getKnowledgeLevels().contains(level))
                        || ((course.getKnowledgeLevels() == null
                                || course.getKnowledgeLevels().isEmpty())
                                && level.equals(course.getKnowledgeLevel())))
                .filter(course -> age == null
                        ? course.getMinAge() == null && course.getMaxAge() == null
                        : (course.getMinAge() == null || course.getMinAge() <= age)
                                && (course.getMaxAge() == null || course.getMaxAge() >= age))
                .toList();
    }


    // Проверяю ответы на сервере и рассчитываю результат по настройкам теста.
    @Transactional
    public DiagnosticResultResponse saveResult(
            Long testId,
            Long sectionId,
            Integer age,
            List<AnswerSubmission> answers
    ) {
        User user = getCurrentStudent();

        if (age == null || age < 5 || age > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Возраст должен быть от 5 до 100 лет"
            );
        }

        if (answers == null || answers.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Необходимо передать ответы на вопросы"
            );
        }

        DiagnosticTest test = getActiveTest(testId, sectionId);
        List<AdminDiagnosticDto.QuestionDto> questions =
                getActiveQuestions(test);

        if (questions.isEmpty() || answers.size() != questions.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Необходимо ответить на все активные вопросы диагностики"
            );
        }

        Map<String, AnswerSubmission> submittedAnswers =
                new LinkedHashMap<>();

        for (AnswerSubmission answer : answers) {
            if (answer == null
                    || answer.questionId() == null
                    || answer.selectedOption() == null
                    || submittedAnswers.putIfAbsent(
                            answer.questionId(),
                            answer
                    ) != null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Ответы содержат пустые или повторяющиеся вопросы"
                );
            }
        }

        int correctAnswers = 0;
        Map<String, TopicStats> topicStats = new LinkedHashMap<>();

        for (AdminDiagnosticDto.QuestionDto question : questions) {
            AnswerSubmission answer = submittedAnswers.get(question.id());

            if (answer == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Отсутствует ответ на один из вопросов"
                );
            }

            if (question.options() == null
                    || question.correctOption() == null
                    || question.correctOption() < 0
                    || question.correctOption() >= question.options().size()
                    || answer.selectedOption() < -1
                    || answer.selectedOption() >= question.options().size()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Выбран недопустимый вариант ответа"
                );
            }

            boolean correct =
                    answer.selectedOption().equals(question.correctOption());

            if (correct) {
                correctAnswers++;
            }

            TopicStats stats = topicStats.computeIfAbsent(
                    question.topic(),
                    key -> new TopicStats()
            );

            stats.total++;

            if (correct) {
                stats.correct++;
            }
        }

        int totalQuestions = questions.size();
        int scorePercent = Math.round(
                correctAnswers * 100.0f / totalQuestions
        );

        String knowledgeLevel = determineKnowledgeLevel(
                scorePercent,
                test
        );

        List<Course> recommendedCourses = getRecommendedCourses(
                test,
                knowledgeLevel,
                age
        );

        Course firstRecommendedCourse = recommendedCourses.isEmpty()
                ? null
                : recommendedCourses.get(0);

        Map<String, TopicResult> topicResults = new LinkedHashMap<>();

        topicStats.forEach((topic, stats) ->
                topicResults.put(
                        topic,
                        new TopicResult(stats.total, stats.correct)
                )
        );

        String topicResultsJson;
        String recommendedCoursesJson;

        try {
            topicResultsJson = objectMapper.writeValueAsString(topicResults);

            recommendedCoursesJson = objectMapper.writeValueAsString(
                    recommendedCourses.stream()
                            .map(course ->
                                    new DiagnosticResultResponse.RecommendedCourseResponse(
                                            course.getId(),
                                            course.getTitle()
                                    )
                            )
                            .toList()
            );

        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Не удалось сохранить результат диагностики",
                    exception
            );
        }

        DiagnosticResult result = new DiagnosticResult(
                user,
                test.getSection(),
                firstRecommendedCourse,
                totalQuestions,
                correctAnswers,
                scorePercent,
                knowledgeLevel,
                age,
                topicResultsJson
        );

        result.setRecommendedCoursesJson(recommendedCoursesJson);
        result.setDiagnosticTest(test);

        return toResponse(diagnosticResultRepository.save(result));
    }

    // Получаю последний результат диагностики текущего ученика.
    @Transactional(readOnly = true)
    public DiagnosticResultResponse getLatestResult() {
        User user = getCurrentStudent();

        DiagnosticResult result = diagnosticResultRepository
                .findFirstByUser_IdOrderByCompletedAtDesc(user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Результаты диагностики ещё не сохранены"
                ));

        return toResponse(result);
    }

    // Преобразую сохранённый результат в DTO для кабинета ученика.
    private DiagnosticResultResponse toResponse(DiagnosticResult result) {
        DiagnosticResultResponse response =
                new DiagnosticResultResponse();

        response.setId(result.getId());
        response.setSectionName(
                result.getSection() != null
                        ? result.getSection().getName()
                        : null
        );

        response.setTestId(
                result.getDiagnosticTest() != null
                        ? result.getDiagnosticTest().getId()
                        : null
        );
        response.setTestTitle(
                result.getDiagnosticTest() != null
                        ? result.getDiagnosticTest().getTitle()
                        : null
        );
        response.setTotalQuestions(result.getTotalQuestions());
        response.setCorrectAnswers(result.getCorrectAnswers());
        response.setScorePercent(result.getScorePercent());
        response.setAge(result.getAge());
        response.setKnowledgeLevel(result.getKnowledgeLevel());

        response.setRecommendedCourseId(
                result.getRecommendedCourse() != null
                        ? result.getRecommendedCourse().getId()
                        : null
        );
        response.setRecommendedCourseTitle(
                result.getRecommendedCourse() != null
                        ? result.getRecommendedCourse().getTitle()
                        : null
        );

        List<DiagnosticResultResponse.RecommendedCourseResponse> courses =
                new ArrayList<>();

        if (result.getRecommendedCoursesJson() != null
                && !result.getRecommendedCoursesJson().isBlank()) {
            try {
                courses = objectMapper.readValue(
                        result.getRecommendedCoursesJson(),
                        new TypeReference<>() {}
                );
            } catch (JsonProcessingException exception) {
                throw new IllegalStateException(
                        "Не удалось прочитать сохранённые рекомендации",
                        exception
                );
            }
        }

        // Сохраняю совместимость со старыми результатами с одним курсом.
        if (courses.isEmpty() && result.getRecommendedCourse() != null) {
            courses.add(
                    new DiagnosticResultResponse.RecommendedCourseResponse(
                            result.getRecommendedCourse().getId(),
                            result.getRecommendedCourse().getTitle()
                    )
            );
        }

        response.setRecommendedCourses(courses);
        response.setTopicResultsJson(result.getTopicResultsJson());
        response.setCompletedAt(result.getCompletedAt());

        return response;
    }

    public record AnswerSubmission(
            String questionId,
            Integer selectedOption
    ) {}

    private static class TopicStats {
        private int total;
        private int correct;
    }

    private record TopicResult(int total, int correct) {}
}
