package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.edupath.dto.DiagnosticResultResponse;
import ru.edupath.dto.DiagnosticTestOptionResponse;
import ru.edupath.service.DiagnosticQuestionService;
import ru.edupath.service.DiagnosticService;

import java.util.List;

// Предоставляю API для выбора и прохождения входной диагностики учениками.
@RestController
@RequestMapping("/api/diagnostic")
public class DiagnosticController {

    private final DiagnosticService diagnosticService;

    // Подключаю сервис диагностики.
    public DiagnosticController(DiagnosticService diagnosticService) {
        this.diagnosticService = diagnosticService;
    }

    // Возвращаю список активных тестов выбранного направления.
    @GetMapping("/tests")
    public List<DiagnosticTestOptionResponse> getTests(
            @RequestParam Long sectionId
    ) {
        return diagnosticService.getAvailableTests(sectionId);
    }

    // Возвращаю вопросы выбранного теста без правильных ответов.
    // sectionId оставляю для совместимости со старым экраном.
    @GetMapping("/questions")
    public List<DiagnosticQuestionService.PublicQuestion> getQuestions(
            @RequestParam(required = false) Long testId,
            @RequestParam(required = false) Long sectionId
    ) {
        return diagnosticService.getQuestions(testId, sectionId);
    }

    // Принимаю ответы и сохраняю результат именно выбранного теста.
    @PostMapping("/results")
    @ResponseStatus(HttpStatus.CREATED)
    public DiagnosticResultResponse saveResult(
            @RequestBody DiagnosticSubmission submission
    ) {
        if (submission == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Необходимо передать ответы диагностики"
            );
        }

        return diagnosticService.saveResult(
                submission.testId(),
                submission.sectionId(),
                submission.age(),
                submission.answers()
        );
    }

    // Возвращаю последний результат диагностики текущего ученика.
    @GetMapping("/results/latest")
    public DiagnosticResultResponse getLatestResult() {
        return diagnosticService.getLatestResult();
    }

    // Описываю структуру запроса с ответами и выбранным тестом.
    public record DiagnosticSubmission(
            Long testId,
            Long sectionId,
            Integer age,
            List<DiagnosticService.AnswerSubmission> answers
    ) {
    }
}
