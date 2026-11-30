package ru.edupath.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;

// Сохраняю отдельные события персонального расписания ученика.
@Entity
@Table(name = "user_schedule_entries")
public class UserScheduleEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю событие с учеником, для которого оно создано.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // При необходимости связываю событие с конкретным курсом.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    // При необходимости связываю событие с конкретным уроком.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    // При необходимости связываю событие с заданием.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    // Сохраняю название события в расписании.
    @Column(nullable = false, length = 200)
    private String title;

    // Сохраняю дополнительные инструкции ученику.
    @Column(length = 2000)
    private String description;

    // Сохраняю дату события.
    @Column(nullable = false)
    private LocalDate scheduledDate;

    // Сохраняю время начала по московскому времени.
    private LocalTime startTime;

    // Сохраняю время окончания по московскому времени.
    private LocalTime endTime;

    // Позволяю временно скрывать событие без удаления записи.
    @Column(nullable = false)
    private boolean enabled = true;

    // Отличаю автоматически сформированные занятия от личных событий ученика.
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean generated = false;

    // Сохраняю тип адаптивной рекомендации: REVIEW, CONTINUE или NEW.
    @Column(length = 20)
    private String type;

    // Объясняю ученику, почему рекомендовано это занятие.
    @Column(length = 1000)
    private String reason;

    // Фиксирую дату создания события.
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Фиксирую дату последнего изменения события.
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public UserScheduleEntry() {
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

    public Lesson getLesson() {
        return lesson;
    }

    public Assignment getAssignment() {
        return assignment;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isGenerated() {
        return generated;
    }

    public String getType() {
        return type;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setType(String type) {
        this.type = type;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public void setCourse(Course course) {
        this.course = course;
    }

    public void setLesson(Lesson lesson) {
        this.lesson = lesson;
    }

    public void setAssignment(Assignment assignment) {
        this.assignment = assignment;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setScheduledDate(LocalDate scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setGenerated(boolean generated) {
        this.generated = generated;
    }
}