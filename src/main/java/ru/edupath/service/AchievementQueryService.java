package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.AchievementResponse;
import ru.edupath.entity.GamificationProfile;
import ru.edupath.entity.StudentAchievement;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.DailyGoalCompletionRepository;
import ru.edupath.repository.GamificationProfileRepository;
import ru.edupath.repository.LessonProgressRepository;
import ru.edupath.repository.StudentAchievementRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.util.UserTimeZone;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Формирую список достижений ученика и рассчитываю прогресс к наградам.
@Service
public class AchievementQueryService {

    private final UserRepository userRepository;
    private final GamificationProfileRepository profileRepository;
    private final StudentAchievementRepository achievementRepository;
    private final DailyGoalCompletionRepository dailyGoalRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final AchievementService achievementService;

    public AchievementQueryService(
            UserRepository userRepository,
            GamificationProfileRepository profileRepository,
            StudentAchievementRepository achievementRepository,
            DailyGoalCompletionRepository dailyGoalRepository,
            LessonProgressRepository lessonProgressRepository,
            AchievementService achievementService
    ) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.achievementRepository = achievementRepository;
        this.dailyGoalRepository = dailyGoalRepository;
        this.lessonProgressRepository = lessonProgressRepository;
        this.achievementService = achievementService;
    }

    // Получаю все достижения текущего ученика.
    @Transactional
    public List<AchievementResponse> getMyAchievements(String email) {
        User student = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));

        if (!student.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Достижения доступны ученику"
            );
        }

        Long userId = student.getId();

        // Получаю сохранённый игровой профиль ученика.
        GamificationProfile profile = profileRepository
                .findByUser_Id(userId)
                .orElse(null);

        int currentStreak = profile == null
                ? 0
                : safeValue(profile.getCurrentStreak());

        // Сверяю прежние результаты ученика и выдаю уже заслуженные награды.
        achievementService.checkLessonAchievements(student);
        achievementService.checkStreakAchievement(student, currentStreak);

        // Засчитываю уже выполненную сегодня дневную цель.
        if (profile != null
                && profile.getDailyXpDate() != null
                && profile.getDailyXpDate().equals(UserTimeZone.today(student))
                && safeValue(profile.getDailyGoalXp()) > 0
                && safeValue(profile.getDailyXp()) >= safeValue(profile.getDailyGoalXp())) {
            achievementService.recordDailyGoalCompletion(
                    student,
                    profile.getDailyXpDate()
            );
        }

        achievementService.checkDailyGoalAchievement(student);

        // Считаю только фактически завершённые уроки.
        long completedLessons =
                lessonProgressRepository
                        .countByUser_IdAndCompletedAtIsNotNull(userId);

        // Считаю курсы, в которых есть завершённые уроки.
        long completedCourses =
                lessonProgressRepository.countDistinctCompletedCourses(
                        userId
                );

        // Получаю количество разных дней с выполненной дневной целью.
        long completedGoalDays =
                dailyGoalRepository.countByUser_Id(userId);

        // Получаю уже выданные награды.
        List<StudentAchievement> earnedAchievements =
                achievementRepository
                        .findAllByUser_IdOrderByEarnedAtDesc(userId);

        Map<String, StudentAchievement> earnedByCode = new HashMap<>();

        for (StudentAchievement achievement : earnedAchievements) {
            earnedByCode.put(
                    achievement.getAchievementCode(),
                    achievement
            );
        }

        List<AchievementResponse> result = new ArrayList<>();

        // Добавляю достижение за первый завершённый урок.
        addAchievement(
                result,
                earnedByCode,
                AchievementService.FIRST_LESSON,
                "Первый шаг",
                "Заверши свой первый урок",
                "🌱",
                completedLessons,
                1
        );

        // Добавляю достижение за серию из семи учебных дней.
        addAchievement(
                result,
                earnedByCode,
                AchievementService.STREAK_7,
                "Семь дней",
                "Сохрани серию из семи учебных дней",
                "🔥",
                currentStreak,
                7
        );

        // Добавляю достижение за десять завершённых уроков.
        addAchievement(
                result,
                earnedByCode,
                AchievementService.LESSONS_10,
                "Десятка",
                "Заверши десять уроков",
                "⚡",
                completedLessons,
                10
        );

        // Добавляю достижение за пятьдесят завершённых уроков.
        addAchievement(
                result,
                earnedByCode,
                AchievementService.LESSONS_50,
                "Полсотни",
                "Заверши пятьдесят уроков",
                "🏆",
                completedLessons,
                50
        );

        // Добавляю достижение за выполнение дневной цели в семь дней.
        addAchievement(
                result,
                earnedByCode,
                AchievementService.DAILY_GOAL_7,
                "Сила привычки",
                "Набери 10 XP за день (1 завершённый урок) в 7 разных дней",
                "🎯",
                completedGoalDays,
                7
        );

        // Добавляю достижение за обучение на трёх разных курсах.
        addAchievement(
                result,
                earnedByCode,
                AchievementService.COURSES_3,
                "Исследователь",
                "Заверши уроки в трёх разных курсах",
                "📚",
                completedCourses,
                3
        );

        return result;
    }

    // Добавляю награду и ограничиваю отображаемый прогресс её целью.
    private void addAchievement(
            List<AchievementResponse> result,
            Map<String, StudentAchievement> earnedByCode,
            String code,
            String title,
            String description,
            String icon,
            long currentProgress,
            long target
    ) {
        StudentAchievement earned = earnedByCode.get(code);

        long progress = Math.min(
                target,
                Math.max(0, currentProgress)
        );

        result.add(new AchievementResponse(
                code,
                title,
                description,
                icon,
                earned != null,
                earned == null ? null : earned.getEarnedAt(),
                progress,
                target
        ));
    }

    // Защищаю расчёты от отсутствующих значений.
    private int safeValue(Integer value) {
        return value == null ? 0 : value;
    }
}
