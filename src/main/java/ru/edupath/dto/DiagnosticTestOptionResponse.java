package ru.edupath.dto;

// Передаю ученику название доступной для прохождения диагностики.
public record DiagnosticTestOptionResponse(
        Long id,
        String title
) {
}
