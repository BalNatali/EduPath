package ru.edupath.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

// Сохраняю историю расписания, чтобы изменения не затрагивали прошлые дни.
@Entity
@Table(
        name = "user_schedule_history",
        indexes = {
                @Index(
                        name = "idx_schedule_history_user_date",
                        columnList = "user_id, effective_from"
                )
        }
)
public class UserScheduleHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю запись истории с учеником.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Сохраняю дни недели, действующие с указанной даты.
    @Column(name = "days_of_week", nullable = false, length = 100)
    private String daysOfWeek;

    // Определяю дату начала действия этого расписания.
    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    public UserScheduleHistory() {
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

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public void setDaysOfWeek(String daysOfWeek) {
        this.daysOfWeek = daysOfWeek;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }
}