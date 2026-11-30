package ru.edupath.dto;

// Формирую сводную статистику обучения ученика.
public class ProgressSummaryResponse {

    private long totalLessons;
    private long startedLessons;
    private long completedLessons;
    private double averageScore;
    private double completionPercentage;

    public ProgressSummaryResponse() {
    }

    public ProgressSummaryResponse(
            long totalLessons,
            long startedLessons,
            long completedLessons,
            double averageScore,
            double completionPercentage
    ) {
        this.totalLessons = totalLessons;
        this.startedLessons = startedLessons;
        this.completedLessons = completedLessons;
        this.averageScore = averageScore;
        this.completionPercentage = completionPercentage;
    }

    public long getTotalLessons() {
        return totalLessons;
    }

    public long getStartedLessons() {
        return startedLessons;
    }

    public long getCompletedLessons() {
        return completedLessons;
    }

    public double getAverageScore() {
        return averageScore;
    }

    public double getCompletionPercentage() {
        return completionPercentage;
    }
}