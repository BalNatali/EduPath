package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.GamificationResponse;
import ru.edupath.entity.GamificationProfile;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.GamificationProfileRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.util.UserTimeZone;

import java.time.LocalDate;

// Формирую игровые показатели и определяю состояние серии занятий.
@Service
public class GamificationQueryService {

    private static final int MAX_STREAK_FREEZES = 2;

    private static final String FROZEN_MESSAGE =
            "Пройди занятие, чтобы восстановить серию";

    private final UserRepository userRepository;
    private final GamificationProfileRepository profileRepository;
    private final ScheduleStreakService scheduleStreakService;
    private final StreakFreezeService streakFreezeService;

    public GamificationQueryService(
            UserRepository userRepository,
            GamificationProfileRepository profileRepository,
            ScheduleStreakService scheduleStreakService,
            StreakFreezeService streakFreezeService
    ) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.scheduleStreakService = scheduleStreakService;
        this.streakFreezeService = streakFreezeService;
    }

    // Получаю игровые показатели текущего авторизованного ученика.
    @Transactional
    public GamificationResponse getMyGamification(String email) {
        User student = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));

        if (!student.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Игровые показатели доступны ученику"
            );
        }

        // Получаю профиль или создаю его для нового ученика.
        GamificationProfile profile = profileRepository
                .findByUser_Id(student.getId())
                .orElseGet(() -> {
                    GamificationProfile newProfile =
                            new GamificationProfile();

                    newProfile.setUser(student);
                    newProfile.setStreakFreezeCount(1);
                    newProfile.setLastFreezeRewardMilestone(0);

                    return profileRepository.save(newProfile);
                });

        boolean profileChanged = false;
        // Устанавливаю единую дневную цель: один завершённый урок.
        if (profile.getDailyGoalXp() == null || profile.getDailyGoalXp() != 10) {
            profile.setDailyGoalXp(10);
            profileChanged = true;
        }

        // Выдаю одну начальную заморозку старым профилям.
        if (profile.getStreakFreezeCount() == null) {
            profile.setStreakFreezeCount(1);
            profileChanged = true;
        }

        if (profile.getLastFreezeRewardMilestone() == null) {
            profile.setLastFreezeRewardMilestone(0);
            profileChanged = true;
        }

        // Ограничиваю запас заморозок двумя единицами.
        int freezeCount = Math.max(
                0,
                Math.min(
                        MAX_STREAK_FREEZES,
                        safeValue(profile.getStreakFreezeCount())
                )
        );

        if (freezeCount != safeValue(profile.getStreakFreezeCount())) {
            profile.setStreakFreezeCount(freezeCount);
            profileChanged = true;
        }

        LocalDate today = UserTimeZone.today(student);
        StreakFreezeService.Result missedDaysResult =
                streakFreezeService.processMissedDays(profile, student, today);
        if (missedDaysResult.changed()) {
            profileChanged = true;
        }
        freezeCount = safeValue(profile.getStreakFreezeCount());

        int totalXp = safeValue(profile.getTotalXp());
        int dailyGoalXp = safeValue(profile.getDailyGoalXp());

        // Не показываю вчерашний опыт как результат сегодняшнего дня.
        int dailyXp = today.equals(profile.getDailyXpDate())
                ? safeValue(profile.getDailyXp())
                : 0;

        // Рассчитываю отображаемую серию после обработки пропусков.
        int displayedStreak = safeValue(profile.getCurrentStreak());
        boolean streakFrozen = false;
        LocalDate lastActivity = profile.getLastActivityDate();
        boolean sameTimeZone = profile.getLastActivityTimeZone() != null
                && profile.getLastActivityTimeZone().equals(
                UserTimeZone.zoneId(student).getId()
        );
        // Показываю состояние серии после фактической обработки заморозок.
        if (sameTimeZone
                && lastActivity != null
                && lastActivity.isBefore(today)) {
            int missedStudyDays =
                    scheduleStreakService.countMissedStudyDays(
                            student.getId(),
                            lastActivity.plusDays(1),
                            today.minusDays(1)
                    );
            streakFrozen = missedStudyDays > 0 && displayedStreak > 0;
        }
        // Сохраняю только начальные значения старых профилей.
        // Серию и запас заморозок при чтении не изменяю.
        if (profileChanged) {
            profileRepository.save(profile);
        }

        // Рассчитываю игровой уровень отдельно от уровня знаний.
        int level = totalXp / 100 + 1;

        // Определяю опыт, необходимый до следующего уровня.
        int xpToNextLevel = 100 - totalXp % 100;

        return new GamificationResponse(
                totalXp,
                displayedStreak,
                safeValue(profile.getLongestStreak()),
                freezeCount,
                dailyXp,
                dailyGoalXp,
                dailyGoalXp > 0 && dailyXp >= dailyGoalXp,
                level,
                xpToNextLevel,
                profile.getLastActivityDate(),
                streakFrozen,
                streakFrozen ? FROZEN_MESSAGE : null
        );
    }

    // Защищаю расчёты от отсутствующих значений.
    private int safeValue(Integer value) {
        return value == null ? 0 : value;
    }
}
