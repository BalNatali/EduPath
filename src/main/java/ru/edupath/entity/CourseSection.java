
package ru.edupath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Создаю сущность для хранения разделов курсов в базе данных
@Entity
@Table(name = "course_sections")
public class CourseSection {

    // Создаю уникальный идентификатор раздела
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Сохраняю название раздела, которое должно быть уникальным и обязательным
    @Column(nullable = false, unique = true, length = 100)
    private String name;

    // Сохраняю описание раздела длиной не более 500 символов
    @Column(length = 500)
    private String description;

    // Сохраняю путь к обложке раздела
    @Column(length = 1000)
    private String imageUrl;

    // Создаю пустой конструктор, необходимый для работы JPA
    public CourseSection() {
    }

    // Получаю идентификатор раздела
    public Long getId() {
        return id;
    }

    // Получаю название раздела
    public String getName() {
        return name;
    }

    // Получаю описание раздела
    public String getDescription() {
        return description;
    }

    // Получаю путь к обложке раздела
    public String getImageUrl() {
        return imageUrl;
    }

    // Изменяю название раздела
    public void setName(String name) {
        this.name = name;
    }

    // Изменяю описание раздела
    public void setDescription(String description) {
        this.description = description;
    }

    // Изменяю путь к обложке раздела
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
}
