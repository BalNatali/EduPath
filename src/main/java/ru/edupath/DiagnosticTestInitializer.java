package ru.edupath;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.edupath.dto.AdminDiagnosticDto;
import ru.edupath.entity.CourseSection;
import ru.edupath.entity.DiagnosticTest;
import ru.edupath.repository.CourseSectionRepository;
import ru.edupath.repository.DiagnosticTestRepository;
import ru.edupath.service.DiagnosticQuestionService;

import java.util.List;
import java.util.Map;

@Component
public class DiagnosticTestInitializer implements CommandLineRunner {

    private final DiagnosticTestRepository testRepository;
    private final CourseSectionRepository sectionRepository;
    private final DiagnosticQuestionService questionService;
    private final ObjectMapper mapper;

    public DiagnosticTestInitializer(
            DiagnosticTestRepository testRepository,
            CourseSectionRepository sectionRepository,
            DiagnosticQuestionService questionService,
            ObjectMapper mapper
    ) {
        this.testRepository = testRepository;
        this.sectionRepository = sectionRepository;
        this.questionService = questionService;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Переношу вопросы программирования в отдельную диагностику.
        migrateSection("Программирование",
                "Входная диагностика — Программирование");

        // Переношу вопросы английского в отдельную диагностику.
        migrateSection("Иностранные языки",
                "Входная диагностика — Английский язык");
    }

    private void migrateSection(String sectionName, String testTitle) {
        CourseSection section = sectionRepository.findAll().stream()
                .filter(item -> item.getName() != null)
                .filter(item -> sectionName.equals(item.getName().trim()))
                .findFirst()
                .orElse(null);

        if (section == null) {
            System.out.println(
                    "Диагностика не перенесена: раздел не найден — "
                            + sectionName
            );
            return;
        }

        if (testRepository.existsBySection_Id(section.getId())) {
            System.out.println(
                    "Диагностика уже существует, пропускаю: " + sectionName
            );
            return;
        }

        List<AdminDiagnosticDto.QuestionDto> questions =
                questionService.getQuestionBank(section).stream()
                        .map((question) -> new AdminDiagnosticDto.QuestionDto(
                                question.id(),
                                question.topic(),
                                question.text(),
                                question.options(),
                                question.correctOption(),
                                extractOrder(question.id()),
                                true
                        ))
                        .toList();

        DiagnosticTest test = new DiagnosticTest();
        test.setSection(section);
        test.setTitle(testTitle);
        test.setActive(true);
        test.setBeginnerMaxPercent(40);
        test.setIntermediateMaxPercent(75);

        try {
            test.setQuestionsJson(mapper.writeValueAsString(questions));
            test.setRecommendationsJson(
                    mapper.writeValueAsString(Map.of())
            );
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Не удалось перенести вопросы диагностики",
                    exception
            );
        }

        testRepository.save(test);

        System.out.println(
                "Перенесена диагностика: " + testTitle
                        + ", вопросов: " + questions.size()
        );
    }

    private int extractOrder(String questionId) {
        try {
            return Integer.parseInt(
                    questionId.replaceAll("\\D+", "")
            );
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
