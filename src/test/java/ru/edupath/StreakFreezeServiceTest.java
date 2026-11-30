package ru.edupath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.edupath.entity.GamificationProfile;
import ru.edupath.entity.User;
import ru.edupath.service.ScheduleStreakService;
import ru.edupath.service.StreakFreezeService;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StreakFreezeServiceTest {

    private ScheduleStreakService scheduleStreakService;
    private StreakFreezeService service;
    private User student;

    @BeforeEach
    void setUp() {
        scheduleStreakService = mock(ScheduleStreakService.class);
        service = new StreakFreezeService(scheduleStreakService);
        student = new User();
        student.setTimeZone("Europe/Moscow");
    }

    @Test
    void oneFreezeProtectsOneMissedStudyDay() {
        GamificationProfile profile = profileWithOneFreeze();
        when(scheduleStreakService.countMissedStudyDays(
                null, LocalDate.of(2026, 11, 13), LocalDate.of(2026, 11, 13)
        )).thenReturn(1);

        StreakFreezeService.Result result = service.processMissedDays(
                profile, student, LocalDate.of(2026, 11, 14)
        );

        assertEquals(1, result.missedStudyDays());
        assertFalse(result.streakReset());
        assertEquals(0, profile.getStreakFreezeCount());
        assertEquals(6, profile.getCurrentStreak());
    }

    @Test
    void streakResetsWhenMissedDaysExceedAvailableFreezes() {
        GamificationProfile profile = profileWithOneFreeze();
        when(scheduleStreakService.countMissedStudyDays(
                null, LocalDate.of(2026, 11, 13), LocalDate.of(2026, 11, 14)
        )).thenReturn(2);

        StreakFreezeService.Result result = service.processMissedDays(
                profile, student, LocalDate.of(2026, 11, 15)
        );

        assertEquals(2, result.missedStudyDays());
        assertTrue(result.streakReset());
        assertEquals(0, profile.getStreakFreezeCount());
        assertEquals(0, profile.getCurrentStreak());
        assertEquals(6, profile.getLastResetStreak());
    }

    private GamificationProfile profileWithOneFreeze() {
        GamificationProfile profile = new GamificationProfile();
        profile.setCurrentStreak(6);
        profile.setStreakFreezeCount(1);
        profile.setLastActivityDate(LocalDate.of(2026, 11, 12));
        profile.setLastActivityTimeZone("Europe/Moscow");
        return profile;
    }
}
