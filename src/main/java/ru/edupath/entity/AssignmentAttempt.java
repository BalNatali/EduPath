package ru.edupath.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

// Храню ответ ученика и все данные преподавательской проверки.
@Entity
@Table(name = "assignment_attempts")
public class AssignmentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю ответ с учеником.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Связываю ответ с заданием.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    // Сохраняю ответ ученика.
    @Column(name = "submitted_answer", nullable = false, columnDefinition = "TEXT")
    private String submittedAnswer;

    // Сохраняю результат автоматической проверки.
    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    // Сохраняю этап преподавательской проверки.
    @Column(name = "review_status", nullable = false, length = 30)
    private String reviewStatus = "NOT_REQUIRED";

    // Сохраняю комментарий преподавателя.
    @Column(name = "teacher_comment", length = 2000)
    private String teacherComment;

    // Сохраняю оценку преподавателя.
    @Column(name = "teacher_grade")
    private Integer teacherGrade;

    // Сохраняю дату и время проверки.
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    // Сохраняю имя преподавателя.
    @Column(name = "reviewed_by", length = 150)
    private String reviewedBy;

    // Сохраняю ссылку на файл с обратной связью преподавателя.
    @Column(name = "teacher_file_url", length = 1000)
    private String teacherFileUrl;

    // Сохраняю исходное имя файла преподавателя.
    @Column(name = "teacher_file_name", length = 255)
    private String teacherFileName;

    // Фиксирую дату отправки ответа.
    @Column(name = "attempted_at", nullable = false)
    private LocalDateTime attemptedAt;

    protected AssignmentAttempt() {
    }

    // Создаю новую попытку выполнения задания.
    public AssignmentAttempt(
            User user,
            Assignment assignment,
            String submittedAnswer,
            boolean correct
    ) {
        this.user = user;
        this.assignment = assignment;
        this.submittedAnswer = submittedAnswer;
        this.correct = correct;
        this.reviewStatus = "NOT_REQUIRED";
        this.attemptedAt = LocalDateTime.now();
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

    public String getSubmittedAnswer() {
        return submittedAnswer;
    }

    public boolean isCorrect() {
        return correct;
    }

    public void setCorrect(boolean correct) {
        this.correct = correct;
    }

    public String getReviewStatus() {
        return reviewStatus;
    }

    public void setReviewStatus(String reviewStatus) {
        this.reviewStatus = reviewStatus;
    }

    public String getTeacherComment() {
        return teacherComment;
    }

    public void setTeacherComment(String teacherComment) {
        this.teacherComment = teacherComment;
    }

    public Integer getTeacherGrade() {
        return teacherGrade;
    }

    public void setTeacherGrade(Integer teacherGrade) {
        this.teacherGrade = teacherGrade;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(String reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public String getTeacherFileUrl() {
        return teacherFileUrl;
    }

    public void setTeacherFileUrl(String teacherFileUrl) {
        this.teacherFileUrl = teacherFileUrl;
    }

    public String getTeacherFileName() {
        return teacherFileName;
    }

    public void setTeacherFileName(String teacherFileName) {
        this.teacherFileName = teacherFileName;
    }

    public LocalDateTime getAttemptedAt() {
        return attemptedAt;
    }
}