package ru.edupath.dto;

// Описываю результат проверки ответа и следующий шаг ученика.
public class AnswerCheckResponse {

    private boolean correct;
    private String recommendation;
    private String recommendationType;
    private Long nextLessonId;
    private String nextLessonTitle;

    // Получаю информацию о необходимости ручной проверки ответа.
    private boolean manualReviewRequired;
    private boolean awaitingReview;

    public AnswerCheckResponse() {
    }

    public AnswerCheckResponse(boolean correct) {
        this.correct = correct;
    }

    public AnswerCheckResponse(
            boolean correct,
            String recommendation,
            String recommendationType,
            Long nextLessonId,
            String nextLessonTitle
    ) {
        this.correct = correct;
        this.recommendation = recommendation;
        this.recommendationType = recommendationType;
        this.nextLessonId = nextLessonId;
        this.nextLessonTitle = nextLessonTitle;
    }

    public boolean isCorrect() {
        return correct;
    }

    public void setCorrect(boolean correct) {
        this.correct = correct;
    }

    public String getRecommendation() {
        return recommendation;
    }

    public void setRecommendation(String recommendation) {
        this.recommendation = recommendation;
    }

    public String getRecommendationType() {
        return recommendationType;
    }

    public void setRecommendationType(String recommendationType) {
        this.recommendationType = recommendationType;
    }

    public Long getNextLessonId() {
        return nextLessonId;
    }

    public void setNextLessonId(Long nextLessonId) {
        this.nextLessonId = nextLessonId;
    }

    public String getNextLessonTitle() {
        return nextLessonTitle;
    }

    public void setNextLessonTitle(String nextLessonTitle) {
        this.nextLessonTitle = nextLessonTitle;
    }

    public boolean isManualReviewRequired() {
        return manualReviewRequired;
    }

    public void setManualReviewRequired(boolean manualReviewRequired) {
        this.manualReviewRequired = manualReviewRequired;
    }

    public boolean isAwaitingReview() {
        return awaitingReview;
    }

    public void setAwaitingReview(boolean awaitingReview) {
        this.awaitingReview = awaitingReview;
    }
}