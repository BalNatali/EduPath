package ru.edupath.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.edupath.dto.AdminDiagnosticResultDto;
import ru.edupath.dto.DiagnosticResultResponse;
import ru.edupath.entity.DiagnosticResult;
import ru.edupath.repository.DiagnosticResultRepository;

import java.util.ArrayList;
import java.util.List;

// Предоставляю администратору защищённую историю результатов диагностики.
@RestController
@RequestMapping("/api/admin/diagnostic-results")
public class AdminDiagnosticResultsController {

    private final DiagnosticResultRepository repository;
    private final ObjectMapper objectMapper;

    public AdminDiagnosticResultsController(
            DiagnosticResultRepository repository,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    // Получаю результаты всех учеников в порядке прохождения.
    @GetMapping
    @Transactional(readOnly = true)
    public List<AdminDiagnosticResultDto> findAll() {
        return repository.findAllByOrderByCompletedAtDesc()
                .stream()
                .map(this::toDto)
                .toList();
    }

    // Формирую запись истории без повторного расчёта рекомендаций.
    private AdminDiagnosticResultDto toDto(DiagnosticResult result) {
        List<AdminDiagnosticResultDto.RecommendedCourse> courses =
                new ArrayList<>();

        if (result.getRecommendedCoursesJson() != null
                && !result.getRecommendedCoursesJson().isBlank()) {
            try {
                List<DiagnosticResultResponse.RecommendedCourseResponse> saved =
                        objectMapper.readValue(
                                result.getRecommendedCoursesJson(),
                                new TypeReference<>() {}
                        );

                for (var course : saved) {
                    courses.add(
                            new AdminDiagnosticResultDto.RecommendedCourse(
                                    course.id(),
                                    course.title()
                            )
                    );
                }
            } catch (Exception exception) {
                throw new IllegalStateException(
                        "Не удалось прочитать сохранённые рекомендации результата "
                                + result.getId(),
                        exception
                );
            }
        }

        if (courses.isEmpty() && result.getRecommendedCourse() != null) {
            courses.add(
                    new AdminDiagnosticResultDto.RecommendedCourse(
                            result.getRecommendedCourse().getId(),
                            result.getRecommendedCourse().getTitle()
                    )
            );
        }

        String studentName = result.getUser().getFullName();

        return new AdminDiagnosticResultDto(
                result.getId(),
                result.getUser().getId(),
                studentName,
                result.getUser().getEmail(),
                result.getAge(),
                result.getSection() != null
                        ? result.getSection().getId() : null,
                result.getSection() != null
                        ? result.getSection().getName() : null,
                result.getDiagnosticTest() != null
                        ? result.getDiagnosticTest().getId() : null,
                result.getDiagnosticTest() != null
                        ? result.getDiagnosticTest().getTitle()
                        : "Старый результат",
                result.getTotalQuestions(),
                result.getCorrectAnswers(),
                result.getScorePercent(),
                result.getKnowledgeLevel(),
                courses,
                result.getCompletedAt()
        );
    }
}
