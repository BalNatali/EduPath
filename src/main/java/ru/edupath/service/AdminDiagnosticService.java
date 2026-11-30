package ru.edupath.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.AdminDiagnosticDto;
import ru.edupath.entity.Course;
import ru.edupath.entity.CourseSection;
import ru.edupath.entity.DiagnosticTest;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.CourseSectionRepository;
import ru.edupath.repository.DiagnosticTestRepository;
import ru.edupath.repository.DiagnosticResultRepository;

import java.util.*;

@Service
public class AdminDiagnosticService {

    private static final Set<String> LEVELS =
            Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED");

    private final DiagnosticTestRepository testRepository;
    private final DiagnosticResultRepository resultRepository;
    private final CourseSectionRepository sectionRepository;
    private final CourseRepository courseRepository;
    private final ObjectMapper mapper;

    public AdminDiagnosticService(
            DiagnosticTestRepository testRepository,
            DiagnosticResultRepository resultRepository,
            CourseSectionRepository sectionRepository,
            CourseRepository courseRepository,
            ObjectMapper mapper
    ) {
        this.testRepository = testRepository;
        this.resultRepository = resultRepository;
        this.sectionRepository = sectionRepository;
        this.courseRepository = courseRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<AdminDiagnosticDto> findAll() {
        return testRepository.findAll().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public AdminDiagnosticDto findById(Long id) {
        return toDto(getTest(id));
    }

    @Transactional
    public AdminDiagnosticDto create(AdminDiagnosticDto dto) {
        validate(dto);
        DiagnosticTest test = new DiagnosticTest();
        apply(test, dto);
        return toDto(testRepository.save(test));
    }

    @Transactional
    public AdminDiagnosticDto update(Long id, AdminDiagnosticDto dto) {
        DiagnosticTest test = getTest(id);
        validate(dto);
        apply(test, dto);
        return toDto(testRepository.save(test));
    }

    @Transactional
    public void delete(Long id) {
        DiagnosticTest test = getTest(id);

        if (resultRepository.existsByDiagnosticTest_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "По этой диагностике уже есть результаты. Отключите её вместо удаления."
            );
        }

        testRepository.delete(test);
    }

    private DiagnosticTest getTest(Long id) {
        return testRepository.findById(id).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Диагностика не найдена"
                ));
    }

    private void validate(AdminDiagnosticDto dto) {
        if (dto == null || dto.sectionId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Выберите раздел обучения"
            );
        }
        if (dto.title() == null || dto.title().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Укажите название диагностики"
            );
        }
        sectionRepository.findById(dto.sectionId()).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Раздел обучения не найден"
                ));

        int beginner = dto.beginnerMaxPercent() == null
                ? 40 : dto.beginnerMaxPercent();
        int intermediate = dto.intermediateMaxPercent() == null
                ? 75 : dto.intermediateMaxPercent();

        if (beginner < 0 || beginner > 100
                || intermediate < 0 || intermediate > 100
                || beginner >= intermediate) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Пороги должны быть от 0 до 100, начальный порог должен быть меньше среднего"
            );
        }

        if (dto.questions() == null || dto.questions().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Добавьте хотя бы один вопрос"
            );
        }

        Set<String> ids = new HashSet<>();
        for (var q : dto.questions()) {
            if (q == null || q.id() == null || q.id().isBlank()
                    || !ids.add(q.id())
                    || q.text() == null || q.text().isBlank()
                    || q.topic() == null || q.topic().isBlank()
                    || q.options() == null || q.options().size() < 2
                    || q.options().stream().anyMatch(s -> s == null || s.isBlank())
                    || q.correctOption() == null
                    || q.correctOption() < 0
                    || q.correctOption() >= q.options().size()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Проверьте формулировки, варианты и правильные ответы вопросов"
                );
            }
        }

        Map<String, List<Long>> recommendations =
                dto.recommendations() == null ? Map.of() : dto.recommendations();

        for (var entry : recommendations.entrySet()) {
            if (!LEVELS.contains(entry.getKey())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Неизвестный уровень знаний"
                );
            }
            if (entry.getValue() == null) continue;
            for (Long courseId : entry.getValue()) {
                Course course = courseRepository.findById(courseId).orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.BAD_REQUEST, "Рекомендуемый курс не найден"
                        ));
                if (course.getSection() == null
                        || !Objects.equals(course.getSection().getId(), dto.sectionId())) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Рекомендуемые курсы должны относиться к выбранному разделу"
                    );
                }
            }
        }
    }

    private void apply(DiagnosticTest test, AdminDiagnosticDto dto) {
        CourseSection section = sectionRepository.findById(dto.sectionId())
                .orElseThrow();
        test.setSection(section);
        test.setTitle(dto.title().trim());
        test.setActive(dto.active());
        test.setBeginnerMaxPercent(
                dto.beginnerMaxPercent() == null ? 40 : dto.beginnerMaxPercent()
        );
        test.setIntermediateMaxPercent(
                dto.intermediateMaxPercent() == null ? 75 : dto.intermediateMaxPercent()
        );
        try {
            test.setQuestionsJson(mapper.writeValueAsString(dto.questions()));
            test.setRecommendationsJson(mapper.writeValueAsString(Map.of()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось сохранить настройки диагностики", e);
        }
    }

    private AdminDiagnosticDto toDto(DiagnosticTest test) {
        try {
            List<AdminDiagnosticDto.QuestionDto> questions =
                    mapper.readValue(
                            test.getQuestionsJson(),
                            new TypeReference<>() {}
                    );
            Map<String, List<Long>> recommendations =
                    mapper.readValue(
                            test.getRecommendationsJson(),
                            new TypeReference<>() {}
                    );
            return new AdminDiagnosticDto(
                    test.getId(),
                    test.getSection().getId(),
                    test.getSection().getName(),
                    test.getTitle(),
                    test.isActive(),
                    test.getBeginnerMaxPercent(),
                    test.getIntermediateMaxPercent(),
                    questions,
                    recommendations
            );
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось прочитать настройки диагностики", e);
        }
    }
}
