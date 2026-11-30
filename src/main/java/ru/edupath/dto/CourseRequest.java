package ru.edupath.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

// Получаю параметры курса, включая возрастные ограничения и несколько уровней знаний.
public class CourseRequest {
    @jakarta.validation.constraints.NotBlank(message = "Название курса не может быть пустым")
    @Size(max = 200, message = "Название курса не должно превышать 200 символов")
    private String title;

    @Size(max = 5000, message = "Описание курса не должно превышать 5000 символов")
    private String description;

    private Long sectionId;

    @Size(max = 1000, message = "Путь к обложке не должен превышать 1000 символов")
    private String imageUrl;

    @DecimalMin(value = "0.0", message = "Цена курса не может быть отрицательной")
    private BigDecimal price;

    @Pattern(regexp = "^(BEGINNER|INTERMEDIATE|ADVANCED)?$",
            message = "Уровень должен быть BEGINNER, INTERMEDIATE или ADVANCED")
    private String knowledgeLevel;

    private Set<String> knowledgeLevels = new LinkedHashSet<>();

    @Min(value = 5, message = "Минимальный возраст не может быть меньше 5 лет")
    @Max(value = 100, message = "Минимальный возраст не может быть больше 100 лет")
    private Integer minAge;

    @Min(value = 5, message = "Максимальный возраст не может быть меньше 5 лет")
    @Max(value = 100, message = "Максимальный возраст не может быть больше 100 лет")
    private Integer maxAge;

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Long getSectionId() { return sectionId; }
    public String getImageUrl() { return imageUrl; }
    public BigDecimal getPrice() { return price; }
    public String getKnowledgeLevel() { return knowledgeLevel; }
    public Integer getMinAge() { return minAge; }
    public Integer getMaxAge() { return maxAge; }

    // Поддерживаю прежний формат запроса с одним уровнем.
    public Set<String> getKnowledgeLevels() {
        if ((knowledgeLevels == null || knowledgeLevels.isEmpty())
                && knowledgeLevel != null && !knowledgeLevel.isBlank()) {
            return Set.of(knowledgeLevel);
        }
        return knowledgeLevels == null ? Set.of() : knowledgeLevels;
    }

    public void setTitle(String value) { title = value; }
    public void setDescription(String value) { description = value; }
    public void setSectionId(Long value) { sectionId = value; }
    public void setImageUrl(String value) { imageUrl = value; }
    public void setPrice(BigDecimal value) { price = value; }
    public void setKnowledgeLevel(String value) { knowledgeLevel = value; }
    public void setKnowledgeLevels(Set<String> value) {
        knowledgeLevels = value == null ? new LinkedHashSet<>() : new LinkedHashSet<>(value);
    }
    public void setMinAge(Integer value) { minAge = value; }
    public void setMaxAge(Integer value) { maxAge = value; }
}
