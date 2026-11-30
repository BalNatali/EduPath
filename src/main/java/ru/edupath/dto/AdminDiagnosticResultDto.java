package ru.edupath.dto;

import java.time.LocalDateTime;
import java.util.List;

// Передаю администратору сохранённую историю входной диагностики.
public record AdminDiagnosticResultDto(
        Long id,
        Long studentId,
        String studentName,
        String studentEmail,
        Integer age,
        Long sectionId,
        String sectionName,
        Long testId,
        String testTitle,
        Integer totalQuestions,
        Integer correctAnswers,
        Integer scorePercent,
        String knowledgeLevel,
        List<RecommendedCourse> recommendedCourses,
        LocalDateTime completedAt
) {
    public record RecommendedCourse(Long id, String title) {}
}
