package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.edupath.entity.DailyGoalCompletion;
import ru.edupath.entity.StudentAchievement;
import ru.edupath.entity.User;
import ru.edupath.repository.DailyGoalCompletionRepository;
import ru.edupath.repository.LessonProgressRepository;
import ru.edupath.repository.StudentAchievementRepository;
import ru.edupath.util.UserTimeZone;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Проверяю условия и выдаю ученикам игровые достижения.
@Service
public class AchievementService {

    public static final String FIRST_LESSON = "FIRST_LESSON";
    public static final String STREAK_7 = "STREAK_7";
    public static final String LESSONS_10 = "LESSONS_10";
    public static final String LESSONS_50 = "LESSONS_50";
    public static final String DAILY_GOAL_7 = "DAILY_GOAL_7";
    public static final String COURSES_3 = "COURSES_3";

    private final StudentAchievementRepository achievementRepository;
    private final DailyGoalCompletionRepository dailyGoalRepository;
    private final LessonProgressRepository lessonProgressRepository;

    public AchievementService(
            StudentAchievementRepository achievementRepository,
            DailyGoalCompletionRepository dailyGoalRepository,
            LessonProgressRepository lessonProgressRepository
    ) {
        this.achievementRepository = achievementRepository;
        this.dailyGoalRepository = dailyGoalRepository;
        this.lessonProgressRepository = lessonProgressRepository;
    }

    // Проверяю достижения после первого завершения урока.
    @Transactional
    public void checkLessonAchievements(User student) {
        long completedLessons =
                lessonProgressRepository
                        .countByUser_IdAndCompletedAtIsNotNull(
                                student.getId()
                        );

        // Выдаю награду за первое завершённое занятие.
        if (completedLessons >= 1) {
            grantAchievement(student, FIRST_LESSON);
        }

        // Проверяю достижение за десять завершённых уроков.
        if (completedLessons >= 10) {
            grantAchievement(student, LESSONS_10);
        }

        // Проверяю достижение за пятьдесят завершённых уроков.
        if (completedLessons >= 50) {
            grantAchievement(student, LESSONS_50);
        }

        // Считаю курсы, в которых ученик действительно завершил уроки.
        long completedCourses =
                lessonProgressRepository.countDistinctCompletedCourses(
                        student.getId()
                );

        if (completedCourses >= 3) {
            grantAchievement(student, COURSES_3);
        }
    }

    // Проверяю достижение за серию из семи учебных дней.
    @Transactional
    public void checkStreakAchievement(User student, int currentStreak) {
        if (currentStreak >= 7) {
            grantAchievement(student, STREAK_7);
        }
    }

    // Сохраняю выполнение дневной цели не более одного раза за день.
    @Transactional
    public void recordDailyGoalCompletion(User student, LocalDate date) {
        if (student == null || date == null) {
            return;
        }

        boolean alreadyCompleted =
                dailyGoalRepository.existsByUser_IdAndCompletedDate(
                        student.getId(),
                        date
                );

        if (!alreadyCompleted) {
            DailyGoalCompletion completion =
                    new DailyGoalCompletion();

            completion.setUser(student);
            completion.setCompletedDate(date);

            dailyGoalRepository.save(completion);
        }

        // Считаю количество разных дней с выполненной целью.
        long completedDays =
                dailyGoalRepository.countByUser_Id(student.getId());

        if (completedDays >= 7) {
            grantAchievement(student, DAILY_GOAL_7);
        }
    }

    // Сохраняю награду только при её первом получении.
    // Проверяю, была ли дневная цель выполнена в семи разных днях.
    public void checkDailyGoalAchievement(User student) {
        long completedDays = dailyGoalRepository.countByUser_Id(student.getId());

        if (completedDays >= 7) {
            grantAchievement(student, DAILY_GOAL_7);
        }
    }

    private void grantAchievement(User student, String achievementCode) {
        boolean alreadyEarned =
                achievementRepository
                        .existsByUser_IdAndAchievementCode(
                                student.getId(),
                                achievementCode
                        );

        if (alreadyEarned) {
            return;
        }

        StudentAchievement achievement =
                new StudentAchievement();

        achievement.setUser(student);
        achievement.setAchievementCode(achievementCode);
        achievement.setEarnedAt(
                LocalDateTime.now(UserTimeZone.zoneId(student))
        );

        achievementRepository.save(achievement);
    }
}
