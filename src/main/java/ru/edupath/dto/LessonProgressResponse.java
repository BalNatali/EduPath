package ru.edupath.dto;

import ru.edupath.entity.LessonProgress;

import java.time.LocalDateTime;

// Формирую безопасный ответ с результатами прохождения урока.
public class LessonProgressResponse {

    private Long id;
    private Long lessonId;
    private String lessonTitle;
    private String status;
    private boolean videoWatched;
    private Integer score;
    private Integer attempts;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;

    public LessonProgressResponse() {
    }

    // Переношу в ответ только необходимые поля прогресса.
    public LessonProgressResponse(LessonProgress progress) {
        this.id = progress.getId();
        this.lessonId = progress.getLesson().getId();
        this.lessonTitle = progress.getLesson().getTitle();
        this.status = progress.getStatus();
        this.videoWatched = progress.isVideoWatched();
        this.score = progress.getScore();
        this.attempts = progress.getAttempts();
        this.startedAt = progress.getStartedAt();
        this.completedAt = progress.getCompletedAt();
        this.updatedAt = progress.getUpdatedAt();
    }

    public Long getId() {
        return id;
    }

    public Long getLessonId() {
        return lessonId;
    }

    public String getLessonTitle() {
        return lessonTitle;
    }

    public String getStatus() {
        return status;
    }

    public boolean isVideoWatched() {
        return videoWatched;
    }

    public Integer getScore() {
        return score;
    }

    public Integer getAttempts() {
        return attempts;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}