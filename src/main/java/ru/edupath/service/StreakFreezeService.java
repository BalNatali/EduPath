package ru.edupath.service;

import org.springframework.stereotype.Service;
import ru.edupath.entity.GamificationProfile;
import ru.edupath.entity.User;
import ru.edupath.util.UserTimeZone;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

// Обрабатываю пропущенные учебные дни и списываю заморозки только один раз.
@Service
public class StreakFreezeService {

    private static final int MAX_STREAK_FREEZES = 2;

    private final ScheduleStreakService scheduleStreakService;

    public StreakFreezeService(ScheduleStreakService scheduleStreakService) {
        this.scheduleStreakService = scheduleStreakService;
    }

    // Списываю заморозки за полностью прошедшие учебные дни.
    public Result processMissedDays(
            GamificationProfile profile,
            User student,
            LocalDate today
    ) {
        boolean changed = false;
        LocalDate throughDate = today.minusDays(1);

        int storedFreezeCount = profile.getStreakFreezeCount() == null
                ? 1 : profile.getStreakFreezeCount();

        int freezeCount = Math.max(0, Math.min(MAX_STREAK_FREEZES, storedFreezeCount));

        if (profile.getStreakFreezeCount() == null
                || profile.getStreakFreezeCount() != freezeCount) {
            profile.setStreakFreezeCount(freezeCount);
            changed = true;
        }

        LocalDate lastActivity = profile.getLastActivityDate();

        // До первой активности пропущенных дней нет.
        if (lastActivity == null) {
            if (!Objects.equals(profile.getStreakEvaluatedThrough(), throughDate)) {
                profile.setStreakEvaluatedThrough(throughDate);
                changed = true;
            }
            updateTimestampIfChanged(profile, student, changed);
            return new Result(0, false, changed);
        }

        String currentTimeZone = UserTimeZone.zoneId(student).getId();

        // Не пересчитываю историю при смене часового пояса.
        if (!Objects.equals(profile.getLastActivityTimeZone(), currentTimeZone)) {
            if (!Objects.equals(profile.getStreakEvaluatedThrough(), throughDate)) {
                profile.setStreakEvaluatedThrough(throughDate);
                changed = true;
            }
            updateTimestampIfChanged(profile, student, changed);
            return new Result(0, false, changed);
        }

        LocalDate fromDate = lastActivity.plusDays(1);
        LocalDate evaluatedThrough = profile.getStreakEvaluatedThrough();

        if (evaluatedThrough != null && !evaluatedThrough.isBefore(fromDate)) {
            fromDate = evaluatedThrough.plusDays(1);
        }

        int missedStudyDays = 0;
        if (!fromDate.isAfter(throughDate)) {
            missedStudyDays = scheduleStreakService.countMissedStudyDays(
                    student.getId(), fromDate, throughDate
            );
        }

        boolean streakReset = false;

        if (missedStudyDays > 0) {
            if (missedStudyDays > freezeCount) {
                // Сохраняю серию до первого автоматического сброса.
                int streakBeforeReset = profile.getCurrentStreak() == null
                        ? 0 : profile.getCurrentStreak();
                if (streakBeforeReset > 0) {
                    profile.setLastResetStreak(streakBeforeReset);
                }
                profile.setStreakFreezeCount(0);
                profile.setCurrentStreak(0);
                streakReset = true;
            } else {
                profile.setStreakFreezeCount(freezeCount - missedStudyDays);
            }
            changed = true;
        }

        if (!Objects.equals(profile.getStreakEvaluatedThrough(), throughDate)) {
            profile.setStreakEvaluatedThrough(throughDate);
            changed = true;
        }

        updateTimestampIfChanged(profile, student, changed);
        return new Result(missedStudyDays, streakReset, changed);
    }

    // Обновляю время изменения профиля только при изменении данных.
    private void updateTimestampIfChanged(
            GamificationProfile profile,
            User student,
            boolean changed
    ) {
        if (changed) {
            profile.setUpdatedAt(LocalDateTime.now(UserTimeZone.zoneId(student)));
        }
    }

    public record Result(int missedStudyDays, boolean streakReset, boolean changed) {
    }
}
