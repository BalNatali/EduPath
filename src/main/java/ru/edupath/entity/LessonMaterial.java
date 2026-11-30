package ru.edupath.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Храню отдельный учебный материал, прикреплённый к уроку.
@Entity
@Table(name = "lesson_material")
public class LessonMaterial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю файл с конкретным уроком.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    // Сохраняю исходное имя файла.
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    // Сохраняю внутренний путь к файлу на сервере.
    @Column(name = "file_url", nullable = false, length = 1000)
    private String fileUrl;

    // Фиксирую дату добавления материала.
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public LessonMaterial() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Lesson getLesson() {
        return lesson;
    }

    public String getFileName() {
        return fileName;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setLesson(Lesson lesson) {
        this.lesson = lesson;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }
}