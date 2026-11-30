package ru.edupath.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Храню отдельный дополнительный файл задания.
@Entity
@Table(name = "assignment_file")
public class AssignmentFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю файл с конкретным заданием.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    // Сохраняю исходное имя файла.
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    // Сохраняю внутренний путь к файлу на сервере.
    @Column(name = "file_url", nullable = false, length = 1000)
    private String fileUrl;

    // Фиксирую дату добавления файла.
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public AssignmentFile() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Assignment getAssignment() {
        return assignment;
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

    public void setAssignment(Assignment assignment) {
        this.assignment = assignment;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }
}