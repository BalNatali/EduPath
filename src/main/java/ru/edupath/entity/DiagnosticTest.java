package ru.edupath.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "diagnostic_tests")
public class DiagnosticTest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Разрешаю создавать несколько диагностик в одном разделе.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private CourseSection section;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "beginner_max_percent", nullable = false)
    private Integer beginnerMaxPercent = 40;

    @Column(name = "intermediate_max_percent", nullable = false)
    private Integer intermediateMaxPercent = 75;

    @Column(name = "questions_json", columnDefinition = "TEXT")
    private String questionsJson = "[]";

    @Column(name = "recommendations_json", columnDefinition = "TEXT")
    private String recommendationsJson = "{}";

    public DiagnosticTest() {
    }

    public Long getId() { return id; }
    public CourseSection getSection() { return section; }
    public void setSection(CourseSection section) { this.section = section; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Integer getBeginnerMaxPercent() { return beginnerMaxPercent; }
    public void setBeginnerMaxPercent(Integer value) { this.beginnerMaxPercent = value; }
    public Integer getIntermediateMaxPercent() { return intermediateMaxPercent; }
    public void setIntermediateMaxPercent(Integer value) { this.intermediateMaxPercent = value; }
    public String getQuestionsJson() { return questionsJson; }
    public void setQuestionsJson(String value) { this.questionsJson = value; }
    public String getRecommendationsJson() { return recommendationsJson; }
    public void setRecommendationsJson(String value) { this.recommendationsJson = value; }
}
