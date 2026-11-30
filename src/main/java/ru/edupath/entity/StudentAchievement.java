package ru.edupath.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Сохраняю полученные учеником достижения.
@Entity
@Table(
        name = "student_achievements",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_student_achievement_user_code",
                        columnNames = {"user_id", "achievement_code"}
                )
        }
)
public class StudentAchievement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю достижение с конкретным учеником.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Сохраняю уникальный код достижения.
    @Column(name = "achievement_code", nullable = false, length = 50)
    private String achievementCode;

    // Фиксирую дату и время получения награды.
    @Column(nullable = false)
    private LocalDateTime earnedAt = LocalDateTime.now();

    public StudentAchievement() {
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

    public String getAchievementCode() {
        return achievementCode;
    }

    public void setAchievementCode(String achievementCode) {
        this.achievementCode = achievementCode;
    }

    public LocalDateTime getEarnedAt() {
        return earnedAt;
    }

    public void setEarnedAt(LocalDateTime earnedAt) {
        this.earnedAt = earnedAt;
    }
}
