package ru.edupath.dto;

import java.time.LocalDateTime;

// Передаю безопасные данные об ответе ученика и результате проверки.
public record AssignmentAttemptResponse(

        Long id,
        Long assignmentId,
        String assignmentTitle,
        Long lessonId,
        String lessonTitle,
        String submittedAnswer,
        boolean correct,
        LocalDateTime attemptedAt,
        String reviewStatus,
        String teacherComment,
        Integer teacherGrade,
        LocalDateTime reviewedAt,
        String reviewedBy,
        Long studentId,
        String studentName,
        String subject,
        String direction,
        String assignmentFileUrl,
        String assignmentFileName,
        String teacherFileUrl,
        String teacherFileName,
        String assignmentType

) {

    // Сохраняю совместимость с прежним полным форматом ответа.
    public AssignmentAttemptResponse(
            Long id,
            Long assignmentId,
            String assignmentTitle,
            Long lessonId,
            String lessonTitle,
            String submittedAnswer,
            boolean correct,
            LocalDateTime attemptedAt,
            String reviewStatus,
            String teacherComment,
            Integer teacherGrade,
            LocalDateTime reviewedAt,
            String reviewedBy,
            Long studentId,
            String studentName,
            String subject,
            String direction,
            String assignmentFileUrl,
            String assignmentFileName,
            String teacherFileUrl,
            String teacherFileName
    ) {
        this(
                id,
                assignmentId,
                assignmentTitle,
                lessonId,
                lessonTitle,
                submittedAnswer,
                correct,
                attemptedAt,
                reviewStatus,
                teacherComment,
                teacherGrade,
                reviewedAt,
                reviewedBy,
                studentId,
                studentName,
                subject,
                direction,
                assignmentFileUrl,
                assignmentFileName,
                teacherFileUrl,
                teacherFileName,
                null
        );
    }

    // Сохраняю совместимость с административной историей попыток ученика.
    public AssignmentAttemptResponse(
            Long id,
            Long assignmentId,
            String assignmentTitle,
            Long lessonId,
            String lessonTitle,
            String submittedAnswer,
            boolean correct,
            LocalDateTime attemptedAt,
            String reviewStatus,
            String teacherComment,
            Integer teacherGrade,
            LocalDateTime reviewedAt,
            String reviewedBy,
            Long studentId,
            String studentName
    ) {
        this(
                id,
                assignmentId,
                assignmentTitle,
                lessonId,
                lessonTitle,
                submittedAnswer,
                correct,
                attemptedAt,
                reviewStatus,
                teacherComment,
                teacherGrade,
                reviewedAt,
                reviewedBy,
                studentId,
                studentName,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    // Сохраняю совместимость со старым форматом ответа из AssignmentService.
    public AssignmentAttemptResponse(
            Long id,
            Long assignmentId,
            String assignmentTitle,
            Long lessonId,
            String lessonTitle,
            String submittedAnswer,
            boolean correct,
            LocalDateTime attemptedAt,
            String reviewStatus,
            String teacherComment
    ) {
        this(
                id,
                assignmentId,
                assignmentTitle,
                lessonId,
                lessonTitle,
                submittedAnswer,
                correct,
                attemptedAt,
                reviewStatus,
                teacherComment,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }
}