
package ru.edupath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Создаю отдельную карточку ученика для воронки «Ученики».
@Entity
@Table(
        name = "crm_student_deals",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_crm_student_deal_course_access",
                        columnNames = "course_access_id"
                )
        }
)
public class StudentDeal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю карточку с конкретным учеником.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    // Связываю карточку с конкретным курсом.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // Связываю карточку с записью доступа в административной панели.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "course_access_id",
            nullable = false,
            unique = true
    )
    private UserCourseAccess courseAccess;

    // Сохраняю этап воронки учеников.
    // Допустимые значения: ACTIVE, CLOSING_SOON,
    // ACCESS_CLOSED, UPSELL, GRADUATES.
    @Column(nullable = false, length = 30)
    private String stage = "ACTIVE";

    // Сохраняю дату окончания доступа к курсу.
    @Column(name = "access_until", nullable = false)
    private LocalDate accessUntil;

    // Сохраняю дату создания карточки.
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Сохраняю дату последнего изменения карточки.
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public StudentDeal() {
    }

    // Заполняю даты при создании карточки.
    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    // Обновляю дату изменения карточки.
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getStudent() {
        return student;
    }

    public Course getCourse() {
        return course;
    }

    public UserCourseAccess getCourseAccess() {
        return courseAccess;
    }

    public String getStage() {
        return stage;
    }

    public LocalDate getAccessUntil() {
        return accessUntil;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setStudent(User student) {
        this.student = student;
    }

    public void setCourse(Course course) {
        this.course = course;
    }

    public void setCourseAccess(UserCourseAccess courseAccess) {
        this.courseAccess = courseAccess;
    }

    public void setStage(String stage) {
        this.stage = stage;
    }

    public void setAccessUntil(LocalDate accessUntil) {
        this.accessUntil = accessUntil;
    }
}
