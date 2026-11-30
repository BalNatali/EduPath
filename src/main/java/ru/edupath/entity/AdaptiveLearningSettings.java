package ru.edupath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.LocalTime;

// Храню настройки адаптивного обучения, которые изменяет администратор.
@Entity
@Table(name = "adaptive_learning_settings")
public class AdaptiveLearningSettings {

    @Id
    private Long id = 1L;

    // Определяю количество последних попыток для анализа ошибок.
    @Column(nullable = false)
    private int recentAttemptsCount = 5;

    // Определяю минимальное количество попыток для решения о повторении.
    @Column(nullable = false)
    private int minimumAttemptsForReview = 2;

    // Определяю долю ошибок в процентах для рекомендации повторения.
    @Column(nullable = false)
    private int reviewErrorPercent = 50;

    // Определяю количество рекомендаций на неделю.
    @Column(nullable = false)
    private int recommendationsPerWeek = 5;

    // Определяю рекомендуемую длительность занятия в минутах.
    @Column(nullable = false)
    private int recommendedMinutes = 40;

    // Храню время начала рекомендуемого занятия.
    @Column(nullable = false)
    private LocalTime startTime = LocalTime.of(18, 0);

    // Определяю, нужно ли планировать занятия только по будням.
    @Column(nullable = false)
    private boolean weekdaysOnly = true;

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public AdaptiveLearningSettings() {
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public int getRecentAttemptsCount() {
        return recentAttemptsCount;
    }

    public void setRecentAttemptsCount(int value) {
        recentAttemptsCount = value;
    }

    public int getMinimumAttemptsForReview() {
        return minimumAttemptsForReview;
    }

    public void setMinimumAttemptsForReview(int value) {
        minimumAttemptsForReview = value;
    }

    public int getReviewErrorPercent() {
        return reviewErrorPercent;
    }

    public void setReviewErrorPercent(int value) {
        reviewErrorPercent = value;
    }

    public int getRecommendationsPerWeek() {
        return recommendationsPerWeek;
    }

    public void setRecommendationsPerWeek(int value) {
        recommendationsPerWeek = value;
    }

    public int getRecommendedMinutes() {
        return recommendedMinutes;
    }

    public void setRecommendedMinutes(int value) {
        recommendedMinutes = value;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime value) {
        startTime = value;
    }

    public boolean isWeekdaysOnly() {
        return weekdaysOnly;
    }

    public void setWeekdaysOnly(boolean value) {
        weekdaysOnly = value;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
