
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
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

// Храню отдельное назначение урока или задания конкретному ученику.
@Entity
@Table(
        name = "user_learning_assignments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_user_learning_assignment_lesson",
                        columnNames = {"user_id", "lesson_id"}
                ),
                @UniqueConstraint(
                        name = "uk_user_learning_assignment_assignment",
                        columnNames = {"user_id", "assignment_id"}
                )
        }
)
public class UserLearningAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю назначение с учеником.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Сохраняю курс, в рамках которого назначен материал.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // Указываю урок, если назначен целый урок.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    // Указываю конкретное задание, если назначено отдельное задание.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    // Фиксирую момент назначения.
    @Column(nullable = false)
    private LocalDateTime assignedAt = LocalDateTime.now();

    // Сохраняю необязательный срок выполнения.
    private LocalDateTime dueAt;

    // Храню статус назначения, не подменяя прогресс урока.
    @Column(nullable = false, length = 20)
    private String status = "ASSIGNED";

    // Сохраняю время последнего изменения назначения.
    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public UserLearningAssignment() {
    }

    // Получаю ID назначения.
    public Long getId() {
        return id;
    }

    // Получаю ученика.
    public User getUser() {
        return user;
    }

    // Назначаю материал ученику.
    public void setUser(User user) {
        this.user = user;
    }

    // Получаю курс.
    public Course getCourse() {
        return course;
    }

    // Сохраняю курс назначения.
    public void setCourse(Course course) {
        this.course = course;
    }

    // Получаю назначенный урок.
    public Lesson getLesson() {
        return lesson;
    }

    // Устанавливаю назначенный урок.
    public void setLesson(Lesson lesson) {
        this.lesson = lesson;
    }

    // Получаю назначенное задание.
    public Assignment getAssignment() {
        return assignment;
    }

    // Устанавливаю назначенное задание.
    public void setAssignment(Assignment assignment) {
        this.assignment = assignment;
    }

    // Получаю дату назначения.
    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    // Устанавливаю дату назначения.
    public void setAssignedAt(LocalDateTime assignedAt) {
        this.assignedAt = assignedAt;
    }

    // Получаю срок выполнения.
    public LocalDateTime getDueAt() {
        return dueAt;
    }

    // Устанавливаю срок выполнения.
    public void setDueAt(LocalDateTime dueAt) {
        this.dueAt = dueAt;
    }

    // Получаю статус назначения.
    public String getStatus() {
        return status;
    }

    // Изменяю статус назначения.
    public void setStatus(String status) {
        this.status = status;
    }

    // Получаю время последнего изменения.
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    // Обновляю время изменения.
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
