
package ru.edupath.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

// Храню индивидуальный доступ ученика к конкретному курсу.
@Entity
@Table(
        name = "user_course_access",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_user_course_access_user_course",
                        columnNames = {"user_id", "course_id"}
                )
        }
)
public class UserCourseAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю доступ с конкретным пользователем.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Сохраняю курс, к которому предоставлен доступ.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // Устанавливаю последний календарный день доступа.
    @Column(name = "access_until", nullable = false)
    private LocalDate accessUntil;

    // Позволяю временно отключать доступ без удаления истории.
    @Column(nullable = false)
    private boolean enabled = true;

    // Сохраняю служебное примечание администратора.
    @Column(length = 1000)
    private String note;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public UserCourseAccess() {
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Course getCourse() {
        return course;
    }

    public LocalDate getAccessUntil() {
        return accessUntil;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getNote() {
        return note;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public void setCourse(Course course) {
        this.course = course;
    }

    public void setAccessUntil(LocalDate accessUntil) {
        this.accessUntil = accessUntil;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
