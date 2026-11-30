package ru.edupath.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

// Храню курс, его описание, изображение, раздел, стоимость, возраст и уровни знаний.
@Entity
public class Course {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 200)
    private String title;

    @Column(length = 5000)
    private String description;

    @Column(length = 1000)
    private String imageUrl;

    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = true)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private CourseSection section;

    // Оставляю одиночный уровень для совместимости со старыми клиентами.
    @Column(name = "knowledge_level", length = 30)
    private String knowledgeLevel;

    // Сохраняю все уровни, на которых подходит курс.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "course_knowledge_levels",
            joinColumns = @JoinColumn(name = "course_id"))
    @Column(name = "knowledge_level", length = 30)
    private Set<String> knowledgeLevels = new LinkedHashSet<>();

    @Column(name = "min_age")
    private Integer minAge;

    @Column(name = "max_age")
    private Integer maxAge;

    public Course() {}
    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public CourseSection getSection() { return section; }
    public void setSection(CourseSection section) { this.section = section; }
    public Integer getMinAge() { return minAge; }
    public void setMinAge(Integer minAge) { this.minAge = minAge; }
    public Integer getMaxAge() { return maxAge; }
    public void setMaxAge(Integer maxAge) { this.maxAge = maxAge; }
    public String getKnowledgeLevel() { return knowledgeLevel; }
    public void setKnowledgeLevel(String knowledgeLevel) { this.knowledgeLevel = knowledgeLevel; }
    public Set<String> getKnowledgeLevels() { return knowledgeLevels; }

    public void setKnowledgeLevels(Set<String> knowledgeLevels) {
        this.knowledgeLevels = knowledgeLevels == null
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(knowledgeLevels);
    }
}
