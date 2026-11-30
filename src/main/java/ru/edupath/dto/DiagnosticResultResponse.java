
package ru.edupath.dto;

import java.time.LocalDateTime;

// Передаю ученику результат входного контроля знаний.
public class DiagnosticResultResponse {

    // Передаю идентификатор сохранённого результата.
    private Long id;

    // Передаю название направления диагностики.
    private String sectionName;

    // Передаю идентификатор и название конкретного пройденного теста.
    private Long testId;
    private String testTitle;

    // Передаю количество вопросов в диагностике.
    private Integer totalQuestions;

    // Передаю количество правильных ответов.
    private Integer correctAnswers;

    // Передаю процент правильных ответов.
    private Integer scorePercent;

    // Передаю возраст ученика на момент диагностики.
    private Integer age;

    // Передаю определённый уровень знаний ученика.
    private String knowledgeLevel;

    // Передаю идентификатор рекомендованного курса.
    private Long recommendedCourseId;

    // Передаю название рекомендованного курса.
    private String recommendedCourseTitle;

    // Передаю ученику все курсы, рекомендованные по результатам диагностики.
    private java.util.List<RecommendedCourseResponse> recommendedCourses =
            new java.util.ArrayList<>();

    public record RecommendedCourseResponse(Long id, String title) {}

    // Передаю результаты по отдельным темам.
    private String topicResultsJson;

    // Передаю дату и время завершения диагностики.
    private LocalDateTime completedAt;

    public DiagnosticResultResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSectionName() {
        return sectionName;
    }

    public Long getTestId() {
        return testId;
    }

    public void setTestId(Long testId) {
        this.testId = testId;
    }

    public String getTestTitle() {
        return testTitle;
    }

    public void setTestTitle(String testTitle) {
        this.testTitle = testTitle;
    }

    public void setSectionName(String sectionName) {
        this.sectionName = sectionName;
    }

    public Integer getTotalQuestions() {
        return totalQuestions;
    }

    public void setTotalQuestions(Integer totalQuestions) {
        this.totalQuestions = totalQuestions;
    }

    public Integer getCorrectAnswers() {
        return correctAnswers;
    }

    public void setCorrectAnswers(Integer correctAnswers) {
        this.correctAnswers = correctAnswers;
    }

    public Integer getScorePercent() {
        return scorePercent;
    }

    public void setScorePercent(Integer scorePercent) {
        this.scorePercent = scorePercent;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public String getKnowledgeLevel() {
        return knowledgeLevel;
    }

    public void setKnowledgeLevel(String knowledgeLevel) {
        this.knowledgeLevel = knowledgeLevel;
    }

    public Long getRecommendedCourseId() {
        return recommendedCourseId;
    }

    public void setRecommendedCourseId(Long recommendedCourseId) {
        this.recommendedCourseId = recommendedCourseId;
    }

    public String getRecommendedCourseTitle() {
        return recommendedCourseTitle;
    }

    public void setRecommendedCourseTitle(String recommendedCourseTitle) {
        this.recommendedCourseTitle = recommendedCourseTitle;
    }

    public java.util.List<RecommendedCourseResponse> getRecommendedCourses() {
        return recommendedCourses;
    }

    public void setRecommendedCourses(
            java.util.List<RecommendedCourseResponse> recommendedCourses
    ) {
        this.recommendedCourses = recommendedCourses;
    }

    public String getTopicResultsJson() {
        return topicResultsJson;
    }

    public void setTopicResultsJson(String topicResultsJson) {
        this.topicResultsJson = topicResultsJson;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
