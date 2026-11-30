package ru.edupath.entity;

import jakarta.persistence.*;

import java.time.LocalTime;

// Храню выбранные учеником дни, время начала и количество уроков в день.
@Entity
@Table(name = "user_schedule_preferences", uniqueConstraints = {
        @UniqueConstraint(name = "uk_schedule_preference_user", columnNames = "user_id")
})
public class UserSchedulePreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 100)
    private String daysOfWeek;

    @Column(nullable = false)
    private LocalTime startTime;

    // Сохраняю старое поле для совместимости с существующей базой данных.
    @Column(nullable = false)
    private Integer durationMinutes = 45;

    @Column(nullable = false, columnDefinition = "integer default 1")
    private Integer lessonsPerDay = 1;

    public UserSchedulePreference() {
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getDaysOfWeek() {
        return daysOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public Integer getLessonsPerDay() {
        return lessonsPerDay;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public void setDaysOfWeek(String daysOfWeek) {
        this.daysOfWeek = daysOfWeek;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes == null ? 45 : durationMinutes;
    }

    public void setLessonsPerDay(Integer lessonsPerDay) {
        this.lessonsPerDay = lessonsPerDay == null ? 1 : lessonsPerDay;
    }
}
