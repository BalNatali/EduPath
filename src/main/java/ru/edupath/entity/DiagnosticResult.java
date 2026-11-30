
package ru.edupath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

// Храню результаты входного контроля знаний ученика.
@Entity
@Table(name = "diagnostic_results")
public class DiagnosticResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю результат диагностики с учеником.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Сохраняю направление, по которому проводилась диагностика.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id")
    private CourseSection section;

    // Сохраняю конкретный тест, который проходил ученик.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "diagnostic_test_id")
    private DiagnosticTest diagnosticTest;

    // Сохраняю рекомендуемый курс, если он уже определён.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recommended_course_id")
    private Course recommendedCourse;

    // Сохраняю общее количество вопросов.
    @Column(name = "total_questions", nullable = false)
    private Integer totalQuestions;

    // Сохраняю количество правильных ответов.
    @Column(name = "correct_answers", nullable = false)
    private Integer correctAnswers;

    // Сохраняю процент правильных ответов.
    @Column(name = "score_percent", nullable = false)
    private Integer scorePercent;

    // Сохраняю возраст ученика на момент прохождения диагностики.
    @Column(name = "age")
    private Integer age;

    // Сохраняю определённый уровень знаний.
    @Column(name = "knowledge_level", nullable = false, length = 30)
    private String knowledgeLevel;

    // Сохраняю результаты по темам в формате JSON.
    @Column(name = "topic_results_json", columnDefinition = "TEXT")
    private String topicResultsJson;

    // Сохраняю все рекомендованные курсы для повторного просмотра результата.
    @Column(name = "recommended_courses_json", columnDefinition = "TEXT")
    private String recommendedCoursesJson;

    // Фиксирую время завершения входного контроля.
    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;

    // Создаю пустой объект для JPA.
    protected DiagnosticResult() {
    }

    // Сохраняю результаты завершённой диагностики.
    public DiagnosticResult(
            User user,
            CourseSection section,
            Course recommendedCourse,
            Integer totalQuestions,
            Integer correctAnswers,
            Integer scorePercent,
            String knowledgeLevel,
            String topicResultsJson
    ) {
        this.user = user;
        this.section = section;
        this.recommendedCourse = recommendedCourse;
        this.totalQuestions = totalQuestions;
        this.correctAnswers = correctAnswers;
        this.scorePercent = scorePercent;
        this.knowledgeLevel = knowledgeLevel;
        this.topicResultsJson = topicResultsJson;
        this.completedAt = LocalDateTime.now();
    }

    // Сохраняю возраст вместе с результатом диагностики.
    public DiagnosticResult(
            User user,
            CourseSection section,
            Course recommendedCourse,
            Integer totalQuestions,
            Integer correctAnswers,
            Integer scorePercent,
            String knowledgeLevel,
            Integer age,
            String topicResultsJson
    ) {
        this(
                user,
                section,
                recommendedCourse,
                totalQuestions,
                correctAnswers,
                scorePercent,
                knowledgeLevel,
                topicResultsJson
        );
        this.age = age;
    }


    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public CourseSection getSection() {
        return section;
    }

    public DiagnosticTest getDiagnosticTest() {
        return diagnosticTest;
    }

    public void setDiagnosticTest(DiagnosticTest diagnosticTest) {
        this.diagnosticTest = diagnosticTest;
    }

    public Course getRecommendedCourse() {
        return recommendedCourse;
    }

    public Integer getTotalQuestions() {
        return totalQuestions;
    }

    public Integer getCorrectAnswers() {
        return correctAnswers;
    }

    public Integer getScorePercent() {
        return scorePercent;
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

    public String getTopicResultsJson() {
        return topicResultsJson;
    }

    public String getRecommendedCoursesJson() {
        return recommendedCoursesJson;
    }

    public void setRecommendedCoursesJson(String recommendedCoursesJson) {
        this.recommendedCoursesJson = recommendedCoursesJson;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    // Обновляю результаты после повторной диагностики.
    public void updateResults(
            Course recommendedCourse,
            Integer totalQuestions,
            Integer correctAnswers,
            Integer scorePercent,
            String knowledgeLevel,
            String topicResultsJson
    ) {
        this.recommendedCourse = recommendedCourse;
        this.totalQuestions = totalQuestions;
        this.correctAnswers = correctAnswers;
        this.scorePercent = scorePercent;
        this.knowledgeLevel = knowledgeLevel;
        this.topicResultsJson = topicResultsJson;
        this.completedAt = LocalDateTime.now();
    }
}
