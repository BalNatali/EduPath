package ru.edupath.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

// Сохраняю дни, в которые ученик выполнил дневную цель по опыту.
@Entity
@Table(
        name = "daily_goal_completions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_daily_goal_user_date",
                        columnNames = {"user_id", "completed_date"}
                )
        }
)
public class DailyGoalCompletion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю выполненную цель с учеником.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Сохраняю локальную дату выполнения дневной цели.
    @Column(name = "completed_date", nullable = false)
    private LocalDate completedDate;

    public DailyGoalCompletion() {
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public LocalDate getCompletedDate() {
        return completedDate;
    }

    public void setCompletedDate(LocalDate completedDate) {
        this.completedDate = completedDate;
    }
}
