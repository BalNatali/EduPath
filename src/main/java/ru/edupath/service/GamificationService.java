package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.edupath.entity.GamificationProfile;
import ru.edupath.entity.User;
import ru.edupath.repository.GamificationProfileRepository;
import ru.edupath.util.UserTimeZone;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Начисляю опыт, учитываю заморозки и обновляю игровые показатели ученика.
@Service
public class GamificationService {

    private static final int LESSON_COMPLETION_XP = 10;
    private static final int MAX_STREAK_FREEZES = 2;
    private static final int FREEZE_REWARD_MILESTONE = 7;

    private final GamificationProfileRepository profileRepository;
    private final ScheduleStreakService scheduleStreakService;
    private final StreakFreezeService streakFreezeService;
    private final AchievementService achievementService;

    public GamificationService(
            GamificationProfileRepository profileRepository,
            ScheduleStreakService scheduleStreakService,
            StreakFreezeService streakFreezeService,
            AchievementService achievementService
    ) {
        this.profileRepository = profileRepository;
        this.scheduleStreakService = scheduleStreakService;
        this.streakFreezeService = streakFreezeService;
        this.achievementService = achievementService;
    }

    // Начисляю опыт за завершение урока и обновляю серию занятий.
    @Transactional
    public GamificationProfile recordLessonCompletion(User student) {
        LocalDate today = UserTimeZone.today(student);
        GamificationProfile profile = getOrCreateProfile(student);

        // Начисляю 10 XP за завершение урока.
        profile.setTotalXp(
                safeValue(profile.getTotalXp()) + LESSON_COMPLETION_XP
        );

        // Обновляю дневной опыт.
        if (profile.getDailyXpDate() == null
                || !profile.getDailyXpDate().isEqual(today)) {
            profile.setDailyXpDate(today);
            profile.setDailyXp(0);
        }

        profile.setDailyXp(
                safeValue(profile.getDailyXp()) + LESSON_COMPLETION_XP
        );

        // Засчитываю выполнение дневной цели один раз за календарный день.
        int dailyGoalXp = safeValue(profile.getDailyGoalXp());
        if (dailyGoalXp > 0 && safeValue(profile.getDailyXp()) >= dailyGoalXp) {
            achievementService.recordDailyGoalCompletion(student, today);
        }

        // Учитываю завершение урока как учебную активность.
        updateStreak(profile, student, today);

        return profileRepository.save(profile);
    }

    // Учитываю учебную активность без начисления дополнительного опыта.
    @Transactional
    public GamificationProfile recordLearningActivity(User student) {
        LocalDate today = UserTimeZone.today(student);
        GamificationProfile profile = getOrCreateProfile(student);

        updateStreak(profile, student, today);

        return profileRepository.save(profile);
    }

    // Получаю существующий профиль или создаю новый.
    private GamificationProfile getOrCreateProfile(User student) {
        return profileRepository.findByUser_Id(student.getId())
                .orElseGet(() -> {
                    GamificationProfile newProfile =
                            new GamificationProfile();

                    newProfile.setUser(student);
                    newProfile.setStreakFreezeCount(1);
                    newProfile.setLastFreezeRewardMilestone(0);

                    return newProfile;
                });
    }

    // Обновляю серию с учётом расписания и доступных заморозок.
    private void updateStreak(
            GamificationProfile profile,
            User student,
            LocalDate today
    ) {
        if (profile.getStreakFreezeCount() == null) {
            profile.setStreakFreezeCount(1);
        }
        if (profile.getLastFreezeRewardMilestone() == null) {
            profile.setLastFreezeRewardMilestone(0);
        }

        LocalDate lastActivity = profile.getLastActivityDate();
        String currentTimeZone = UserTimeZone.zoneId(student).getId();

        // Обрабатываю пропущенные учебные дни только один раз.
        StreakFreezeService.Result missedDays =
                streakFreezeService.processMissedDays(profile, student, today);

        // Сохраняю серию при первом переходе на другой часовой пояс.
        if (lastActivity != null
                && profile.getLastActivityTimeZone() != null
                && !profile.getLastActivityTimeZone().equals(currentTimeZone)) {
            profile.setLastActivityDate(today);
            profile.setLastActivityTimeZone(currentTimeZone);
            profile.setStreakEvaluatedThrough(today.minusDays(1));
            profile.setUpdatedAt(LocalDateTime.now(UserTimeZone.zoneId(student)));
            return;
        }

        boolean todayIsStudyDay =
                scheduleStreakService.isStudyDay(student.getId(), today);

        int currentStreak = safeValue(profile.getCurrentStreak());

        // Запускаю новую серию при любой учебной активности.
        if (currentStreak == 0) {
            profile.setCurrentStreak(1);
        } else if (lastActivity != null
                && lastActivity.isBefore(today)
                && todayIsStudyDay) {
            profile.setCurrentStreak(currentStreak + 1);
        }

        profile.setLongestStreak(
                Math.max(
                        safeValue(profile.getLongestStreak()),
                        safeValue(profile.getCurrentStreak())
                )
        );

        updateFreezeRewards(profile);

        achievementService.checkStreakAchievement(
                student,
                safeValue(profile.getCurrentStreak())
        );

        profile.setLastActivityDate(today);
        profile.setLastActivityTimeZone(currentTimeZone);
        profile.setStreakEvaluatedThrough(today.minusDays(1));
        profile.setUpdatedAt(LocalDateTime.now(UserTimeZone.zoneId(student)));
    }

    private void updateFreezeRewards(GamificationProfile profile) {
        int longestStreak = safeValue(profile.getLongestStreak());
        int lastRewardMilestone =
                safeValue(profile.getLastFreezeRewardMilestone());

        int reachedMilestone =
                (longestStreak / FREEZE_REWARD_MILESTONE)
                        * FREEZE_REWARD_MILESTONE;

        if (reachedMilestone <= lastRewardMilestone) {
            return;
        }

        int freezeCount = safeValue(profile.getStreakFreezeCount());

        // Проверяю каждый новый рубеж, начиная с семи дней.
        for (
                int milestone = lastRewardMilestone + FREEZE_REWARD_MILESTONE;
                milestone <= reachedMilestone;
                milestone += FREEZE_REWARD_MILESTONE
        ) {
            // Не превышаю максимальный запас из двух заморозок.
            if (freezeCount < MAX_STREAK_FREEZES) {
                freezeCount++;
            }
        }

        profile.setStreakFreezeCount(freezeCount);

        // Запоминаю последний обработанный рубеж, чтобы не выдавать награду повторно.
        profile.setLastFreezeRewardMilestone(reachedMilestone);
    }

    // Защищаю расчёты от отсутствующих значений.
    private int safeValue(Integer value) {
        return value == null ? 0 : value;
    }
}
