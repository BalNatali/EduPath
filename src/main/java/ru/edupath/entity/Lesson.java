package ru.edupath.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Создаю сущность для хранения уроков курса.
@Entity
@Table(name = "lesson")
public class Lesson {

    // Создаю уникальный ID урока.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Сохраняю название урока.
    @NotBlank(message = "Название урока не может быть пустым")
    @Size(max = 150, message = "Название урока не должно превышать 150 символов")
    @Column(nullable = false, length = 150)
    private String title;

    // Сохраняю описание урока.
    @Size(max = 2000, message = "Описание урока не должно превышать 2000 символов")
    @Column(length = 2000)
    private String description;

    // Сохраняю порядковый номер урока внутри курса.
    @Min(value = 1, message = "Порядковый номер урока должен быть не меньше 1")
    @Column(nullable = false)
    private Integer orderNumber;

    // Сохраняю индивидуальную продолжительность урока в минутах.
    @Min(value = 5, message = "Продолжительность урока должна быть не меньше 5 минут")
    @Max(value = 180, message = "Продолжительность урока не должна превышать 180 минут")
    @Column(nullable = false)
    private Integer durationMinutes = 45;

    // Сохраняю изображение, которое отображается в начале урока.
    @Size(max = 1000)
    @Column(length = 1000)
    private String imageUrl;

    // Сохраняю ссылку на видеоурок.
    @Size(max = 1000, message = "Ссылка на видео не должна превышать 1000 символов")
    @Column(length = 1000)
    private String videoUrl;

    // Сохраняю ссылку на дополнительные материалы урока.
    @Size(max = 1000, message = "Ссылка на материалы не должна превышать 1000 символов")
    @Column(length = 1000)
    private String materialsUrl;

    // Связываю урок с курсом.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private Course course;

    // Создаю пустой конструктор для JPA.
    public Lesson() {
    }

    // Получаю ID урока.
    public Long getId() {
        return id;
    }

    // Получаю название урока.
    public String getTitle() {
        return title;
    }

    // Получаю описание урока.
    public String getDescription() {
        return description;
    }

    // Получаю порядковый номер урока.
    public Integer getOrderNumber() {
        return orderNumber;
    }

    // Получаю продолжительность урока.
    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    // Получаю изображение урока.
    public String getImageUrl() {
        return imageUrl;
    }

    // Получаю ссылку на видеоурок.
    public String getVideoUrl() {
        return videoUrl;
    }

    // Получаю ссылку на материалы урока.
    public String getMaterialsUrl() {
        return materialsUrl;
    }

    // Получаю курс, к которому относится урок.
    public Course getCourse() {
        return course;
    }

    // Устанавливаю название урока.
    public void setTitle(String title) {
        this.title = title;
    }

    // Устанавливаю описание урока.
    public void setDescription(String description) {
        this.description = description;
    }

    // Устанавливаю порядковый номер урока.
    public void setOrderNumber(Integer orderNumber) {
        this.orderNumber = orderNumber;
    }

    // Устанавливаю продолжительность урока.
    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes == null ? 45 : durationMinutes;
    }

    // Сохраняю ссылку на изображение урока.
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    // Сохраняю ссылку на видеоурок.
    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    // Сохраняю ссылку на материалы урока.
    public void setMaterialsUrl(String materialsUrl) {
        this.materialsUrl = materialsUrl;
    }

    // Назначаю урок выбранному курсу.
    public void setCourse(Course course) {
        this.course = course;
    }
}