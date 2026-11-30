package ru.edupath.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

// Создаю отдельный профиль игровых показателей ученика.
@Entity
@Table(
        name = "gamification_profiles",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_gamification_profile_user",
                        columnNames = {"user_id"}
                )
        }
)
public class GamificationProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Связываю игровые показатели с аккаунтом ученика.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    // Сохраняю общий накопленный опыт.
    @Column(nullable = false)
    private Integer totalXp = 0;

    // Сохраняю текущую серию дней обучения.
    @Column(nullable = false)
    private Integer currentStreak = 0;

    // Сохраняю рекордную серию дней обучения.
    @Column(nullable = false)
    private Integer longestStreak = 0;

    // Сохраняю последнюю серию перед автоматическим сбросом.
    @Column(name = "last_reset_streak")
    private Integer lastResetStreak;

    // Запоминаю дату последней учебной активности.
    private LocalDate lastActivityDate;

    // Запоминаю часовой пояс последней активности.
    @Column(name = "last_activity_time_zone", length = 64)
    private String lastActivityTimeZone;

    // Запоминаю дату, до которой уже обработал пропущенные учебные дни.
    @Column(name = "streak_evaluated_through")
    private LocalDate streakEvaluatedThrough;

    // Сохраняю количество доступных заморозок серии.
    // Для существующих профилей устанавливаю начальное значение при чтении.
    @Column(name = "streak_freeze_count")
    private Integer streakFreezeCount = 1;

    // Запоминаю последний рубеж рекордной серии,
    // за который уже начислялась заморозка.
    @Column(name = "last_freeze_reward_milestone")
    private Integer lastFreezeRewardMilestone = 0;

    // Устанавливаю ежедневную цель по опыту.
    @Column(nullable = false)
    private Integer dailyGoalXp = 10;

    // Сохраняю опыт, полученный за текущий день.
    @Column(nullable = false)
    private Integer dailyXp = 0;

    // Запоминаю дату, к которой относится дневной опыт.
    private LocalDate dailyXpDate;

    // Фиксирую время последнего обновления профиля.
    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public GamificationProfile() {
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

    public Integer getTotalXp() {
        return totalXp;
    }

    public void setTotalXp(Integer totalXp) {
        this.totalXp = totalXp;
    }

    public Integer getCurrentStreak() {
        return currentStreak;
    }

    public void setCurrentStreak(Integer currentStreak) {
        this.currentStreak = currentStreak;
    }

    public Integer getLongestStreak() {
        return longestStreak;
    }

    public void setLongestStreak(Integer longestStreak) {
        this.longestStreak = longestStreak;
    }

    public Integer getLastResetStreak() {
        return lastResetStreak;
    }

    public void setLastResetStreak(Integer lastResetStreak) {
        this.lastResetStreak = lastResetStreak;
    }

    public LocalDate getLastActivityDate() {
        return lastActivityDate;
    }

    public void setLastActivityDate(LocalDate lastActivityDate) {
        this.lastActivityDate = lastActivityDate;
    }

    public String getLastActivityTimeZone() {
        return lastActivityTimeZone;
    }

    public void setLastActivityTimeZone(String lastActivityTimeZone) {
        this.lastActivityTimeZone = lastActivityTimeZone;
    }

    public LocalDate getStreakEvaluatedThrough() {
        return streakEvaluatedThrough;
    }

    public void setStreakEvaluatedThrough(LocalDate streakEvaluatedThrough) {
        this.streakEvaluatedThrough = streakEvaluatedThrough;
    }

    public Integer getStreakFreezeCount() {
        return streakFreezeCount;
    }

    public void setStreakFreezeCount(Integer streakFreezeCount) {
        this.streakFreezeCount = streakFreezeCount;
    }

    public Integer getLastFreezeRewardMilestone() {
        return lastFreezeRewardMilestone;
    }

    public void setLastFreezeRewardMilestone(Integer lastFreezeRewardMilestone) {
        this.lastFreezeRewardMilestone = lastFreezeRewardMilestone;
    }

    public Integer getDailyGoalXp() {
        return dailyGoalXp;
    }

    public void setDailyGoalXp(Integer dailyGoalXp) {
        this.dailyGoalXp = dailyGoalXp;
    }

    public Integer getDailyXp() {
        return dailyXp;
    }

    public void setDailyXp(Integer dailyXp) {
        this.dailyXp = dailyXp;
    }

    public LocalDate getDailyXpDate() {
        return dailyXpDate;
    }

    public void setDailyXpDate(LocalDate dailyXpDate) {
        this.dailyXpDate = dailyXpDate;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
