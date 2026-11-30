package ru.edupath.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.entity.GamificationProfile;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.GamificationProfileRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.util.UserTimeZone;

import java.time.LocalDateTime;

// Управляю игровым прогрессом ученика из административной панели.
@RestController
@RequestMapping("/api/admin/gamification/users")
public class AdminGamificationController {

    private static final int MAX_STREAK_FREEZES = 2;

    private final UserRepository userRepository;
    private final GamificationProfileRepository profileRepository;

    public AdminGamificationController(
            UserRepository userRepository,
            GamificationProfileRepository profileRepository
    ) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    // Получаю пользователя и проверяю, что это ученик.
    private User getStudent(Long userId) {
        User student = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));

        if (student.getRole() != UserRole.STUDENT
                && student.getRole() != UserRole.ADULT_STUDENT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Игровой прогресс доступен только ученикам"
            );
        }

        return student;
    }

    // Получаю игровой профиль или создаю его с начальной заморозкой.
    private GamificationProfile getOrCreateProfile(User student) {
        return profileRepository.findByUser_Id(student.getId())
                .orElseGet(() -> {
                    GamificationProfile profile =
                            new GamificationProfile();

                    profile.setUser(student);
                    profile.setStreakFreezeCount(1);
                    profile.setLastFreezeRewardMilestone(0);

                    return profileRepository.save(profile);
                });
    }

    // Нормализую значения старых игровых профилей.
    private void normalizeProfile(GamificationProfile profile) {
        if (profile.getStreakFreezeCount() == null) {
            profile.setStreakFreezeCount(1);
        }

        if (profile.getLastFreezeRewardMilestone() == null) {
            profile.setLastFreezeRewardMilestone(0);
        }

        profile.setStreakFreezeCount(
                Math.max(
                        0,
                        Math.min(
                                MAX_STREAK_FREEZES,
                                profile.getStreakFreezeCount()
                        )
                )
        );
    }

    // Формирую данные игрового прогресса для администратора.
    private AdminGamificationResponse toResponse(
            GamificationProfile profile
    ) {
        return new AdminGamificationResponse(
                safeValue(profile.getCurrentStreak()),
                safeValue(profile.getLongestStreak()),
                safeValue(profile.getStreakFreezeCount()),
                safeValue(profile.getTotalXp()),
                profile.getLastResetStreak(),
                profile.getLastActivityDate()
        );
    }

    // Получаю игровые показатели выбранного ученика.
    @GetMapping("/{userId}")
    @Transactional
    public AdminGamificationResponse getGamification(
            @PathVariable Long userId
    ) {
        User student = getStudent(userId);
        GamificationProfile profile = getOrCreateProfile(student);

        normalizeProfile(profile);

        return toResponse(profileRepository.save(profile));
    }

    // Начисляю одну заморозку, не превышая установленный лимит.
    @PostMapping("/{userId}/freezes")
    @Transactional
    public AdminGamificationResponse grantFreeze(
            @PathVariable Long userId
    ) {
        User student = getStudent(userId);
        GamificationProfile profile = getOrCreateProfile(student);

        normalizeProfile(profile);

        int freezeCount = safeValue(profile.getStreakFreezeCount());

        if (freezeCount >= MAX_STREAK_FREEZES) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "У ученика уже максимальное количество заморозок"
            );
        }

        profile.setStreakFreezeCount(freezeCount + 1);
        updateTimestamp(profile, student);

        return toResponse(profileRepository.save(profile));
    }

    // Восстанавливаю серию без начисления опыта и завершения уроков.
    @PutMapping("/{userId}/streak")
    @Transactional
    public AdminGamificationResponse restoreStreak(
            @PathVariable Long userId,
            @Valid @RequestBody RestoreStreakRequest request
    ) {
        User student = getStudent(userId);
        GamificationProfile profile = getOrCreateProfile(student);

        normalizeProfile(profile);

        int restoredDays = request.days();

        profile.setCurrentStreak(restoredDays);
        // Очищаю сохранённую серию после восстановления.
        profile.setLastResetStreak(null);

        // Не позволяю восстановлению уменьшить прежний рекорд.
        profile.setLongestStreak(
                Math.max(
                        safeValue(profile.getLongestStreak()),
                        restoredDays
                )
        );

        // Устанавливаю контрольную дату восстановления.
        // Это не засчитывает урок и не начисляет XP.
        profile.setLastActivityDate(
                UserTimeZone.today(student)
        );

        profile.setLastActivityTimeZone(
                UserTimeZone.zoneId(student).getId()
        );

        // Фиксирую обработку пропущенных дней на дату восстановления.
        profile.setStreakEvaluatedThrough(
                UserTimeZone.today(student).minusDays(1)
        );

        updateTimestamp(profile, student);

        return toResponse(profileRepository.save(profile));
    }

    // Обновляю время изменения профиля.
    private void updateTimestamp(
            GamificationProfile profile,
            User student
    ) {
        profile.setUpdatedAt(
                LocalDateTime.now(UserTimeZone.zoneId(student))
        );
    }

    // Защищаю расчёты от отсутствующих значений.
    private int safeValue(Integer value) {
        return value == null ? 0 : value;
    }

    public record RestoreStreakRequest(
            @Min(1)
            @Max(100000)
            Integer days
    ) {
    }

    public record AdminGamificationResponse(
            int currentStreak,
            int longestStreak,
            int streakFreezeCount,
            int totalXp,
            Integer lastResetStreak,
            java.time.LocalDate lastActivityDate
    ) {
    }
}