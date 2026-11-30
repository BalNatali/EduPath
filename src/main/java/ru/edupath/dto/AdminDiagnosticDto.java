package ru.edupath.dto;

import java.util.List;
import java.util.Map;

public record AdminDiagnosticDto(
        Long id,
        Long sectionId,
        String sectionName,
        String title,
        boolean active,
        Integer beginnerMaxPercent,
        Integer intermediateMaxPercent,
        List<QuestionDto> questions,
        Map<String, List<Long>> recommendations
) {
    public record QuestionDto(
            String id,
            String topic,
            String text,
            List<String> options,
            Integer correctOption,
            Integer sortOrder,
            boolean active
    ) {}
}
