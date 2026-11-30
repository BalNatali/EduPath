package ru.edupath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

// Храню сведения о файлах, которые ученики загружают для ответов.
@Entity
@Table(name = "assignment_submission_uploads")
public class AssignmentSubmissionUpload {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю загруженный файл с учеником, который его отправил.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Связываю загруженный файл с конкретным заданием.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    // Сохраняю внутренний URL загруженного файла.
    @Column(name = "file_url", nullable = false, length = 1000)
    private String fileUrl;

    // Сохраняю исходное имя файла для отображения.
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    // Фиксирую дату и время загрузки.
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected AssignmentSubmissionUpload() {
    }

    public AssignmentSubmissionUpload(
            User user,
            Assignment assignment,
            String fileUrl,
            String fileName
    ) {
        this.user = user;
        this.assignment = assignment;
        this.fileUrl = fileUrl;
        this.fileName = fileName;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Assignment getAssignment() {
        return assignment;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public String getFileName() {
        return fileName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
