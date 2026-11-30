package ru.edupath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import ru.edupath.entity.AdaptiveLearningSettings;
import ru.edupath.entity.Assignment;
import ru.edupath.entity.AssignmentAttempt;
import ru.edupath.entity.Course;
import ru.edupath.entity.DiagnosticResult;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.LessonProgress;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserSchedulePreference;
import ru.edupath.entity.UserScheduleEntry;
import ru.edupath.repository.AdaptiveLearningSettingsRepository;
import ru.edupath.repository.AssignmentAttemptRepository;
import ru.edupath.repository.DiagnosticResultRepository;
import ru.edupath.repository.LessonProgressRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserScheduleEntryRepository;
import ru.edupath.repository.UserSchedulePreferenceRepository;
import ru.edupath.service.AdaptiveScheduleService;
import ru.edupath.service.AdaptiveScheduleService.Recommendation;
import ru.edupath.util.UserTimeZone;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Проверяю ранжирование уроков и построение расписания без обращения к базе данных.
class AdaptiveScheduleServiceTest {

    private UserCourseAccessRepository accesses;
    private LessonRepository lessons;
    private LessonProgressRepository progress;
    private AssignmentAttemptRepository attempts;
    private AdaptiveLearningSettingsRepository settingsRepository;
    private DiagnosticResultRepository diagnostics;
    private UserSchedulePreferenceRepository preferences;
    private UserScheduleEntryRepository entries;
    private AdaptiveScheduleService service;
    private User student;

    @BeforeEach
    void setUp() {
        accesses = mock(UserCourseAccessRepository.class);
        lessons = mock(LessonRepository.class);
        progress = mock(LessonProgressRepository.class);
        attempts = mock(AssignmentAttemptRepository.class);
        settingsRepository = mock(AdaptiveLearningSettingsRepository.class);
        diagnostics = mock(DiagnosticResultRepository.class);
        preferences = mock(UserSchedulePreferenceRepository.class);
        entries = mock(UserScheduleEntryRepository.class);

        service = new AdaptiveScheduleService(
                accesses, lessons, progress, attempts,
                settingsRepository, diagnostics, preferences, entries
        );

        student = new User();
        ReflectionTestUtils.setField(student, "id", 1L);
        student.setTimeZone("Europe/Moscow");

        // Задаю настройки алгоритма явно, чтобы тест не зависел от значений по умолчанию.
        AdaptiveLearningSettings settings = new AdaptiveLearningSettings();
        settings.setRecentAttemptsCount(3);
        settings.setMinimumAttemptsForReview(2);
        settings.setReviewErrorPercent(50);
        settings.setRecommendationsPerWeek(100);
        settings.setRecommendedMinutes(40);
        settings.setWeekdaysOnly(false);

        when(settingsRepository.findById(1L)).thenReturn(Optional.of(settings));
        when(diagnostics.findFirstByUser_IdOrderByCompletedAtDesc(1L)).thenReturn(Optional.empty());
        when(progress.findByUserId(1L)).thenReturn(List.of());
        when(attempts.findByUserId(1L)).thenReturn(List.of());
        when(entries.save(any(UserScheduleEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void reviewComesBeforeContinueAndNewLessons() {
        Course course = course(1L, "Математика");
        Lesson completed = lesson(10L, 1, course, 40);
        Lesson inProgress = lesson(11L, 2, course, 40);
        Lesson fresh = lesson(12L, 3, course, 40);
        Lesson weak = lesson(13L, 4, course, 40);

        grantAccess(course, LocalDate.now().plusDays(30));
        when(lessons.findByCourseIdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(completed, inProgress, fresh, weak));
        when(progress.findByUserId(1L)).thenReturn(List.of(
                progress(completed, "COMPLETED"),
                progress(inProgress, "IN_PROGRESS")
        ));
        // Три последние попытки по уроку 13 ошибочны, значит материал нужно повторить.
        // Создаю попытки до настройки заглушки, чтобы не вкладывать одну заглушку в другую.
        List<AssignmentAttempt> weakAttempts = List.of(
                attempt(weak, false), attempt(weak, false), attempt(weak, false)
        );
        when(attempts.findByUserId(1L)).thenReturn(weakAttempts);

        List<Recommendation> result = service.recommendations(student);

        assertEquals(3, result.size(), "Завершённый урок не должен попадать в рекомендации");
        assertEquals("REVIEW", result.get(0).type());
        assertEquals(13L, result.get(0).lesson().getId());
        assertEquals("CONTINUE", result.get(1).type());
        assertEquals(11L, result.get(1).lesson().getId());
        assertEquals("NEW", result.get(2).type());
        assertEquals(12L, result.get(2).lesson().getId());
    }

    @Test
    void diagnosticRecommendedCourseIsFirstAmongNewLessons() {
        Course first = course(1L, "Английский");
        Course second = course(2L, "Математика");

        grantAccess(first, LocalDate.now().plusDays(10));
        grantAccess(second, LocalDate.now().plusDays(10));
        when(lessons.findByCourseIdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(lesson(20L, 1, first, 40)));
        when(lessons.findByCourseIdOrderByOrderIndexAsc(2L))
                .thenReturn(List.of(lesson(21L, 1, second, 40)));

        DiagnosticResult diagnostic = mock(DiagnosticResult.class);
        when(diagnostic.getRecommendedCourse()).thenReturn(second);
        when(diagnostics.findFirstByUser_IdOrderByCompletedAtDesc(1L))
                .thenReturn(Optional.of(diagnostic));

        List<Recommendation> result = service.recommendations(student);

        assertEquals(2, result.size());
        assertEquals(2L, result.get(0).course().getId(),
                "Курс из результата диагностики должен идти первым");
    }

    @Test
    void expiredAccessGivesNoRecommendations() {
        Course course = course(1L, "Математика");

        grantAccess(course, LocalDate.now().minusDays(1));
        when(lessons.findByCourseIdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(lesson(10L, 1, course, 40)));

        assertTrue(service.recommendations(student).isEmpty());
    }

    @Test
    void generatedLessonsDoNotStartTodayWhenPreferredTimeHasPassed() {
        Course course = course(1L, "Математика");
        LocalDate today = UserTimeZone.today(student);

        grantAccess(course, today.plusDays(30));
        when(lessons.findByCourseIdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(lesson(30L, 1, course, 30)));

        UserSchedulePreference preference = new UserSchedulePreference();
        ReflectionTestUtils.setField(preference, "user", student);
        ReflectionTestUtils.setField(preference, "daysOfWeek",
                "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY");
        ReflectionTestUtils.setField(preference, "startTime", LocalTime.MIDNIGHT);
        ReflectionTestUtils.setField(preference, "lessonsPerDay", 1);
        when(preferences.findByUser_Id(1L)).thenReturn(Optional.of(preference));
        when(entries.findAllByUser_IdOrderByScheduledDateAscStartTimeAsc(1L))
                .thenReturn(List.of());

        service.rebuildForPreferenceChange(student);

        ArgumentCaptor<UserScheduleEntry> captor =
                ArgumentCaptor.forClass(UserScheduleEntry.class);
        verify(entries).save(captor.capture());
        assertTrue(captor.getValue().getScheduledDate().isAfter(today),
                "Занятие не должно создаваться на прошедшее время сегодняшнего дня");
    }

    @Test
    void generatedLessonsSkipManualEventAndFollowEachOther() {
        Course course = course(1L, "Математика");
        LocalDate today = UserTimeZone.today(student);

        grantAccess(course, today.plusDays(60));
        when(lessons.findByCourseIdOrderByOrderIndexAsc(1L)).thenReturn(List.of(
                lesson(10L, 1, course, 30),
                lesson(11L, 2, course, 30)
        ));

        UserSchedulePreference preference = new UserSchedulePreference();
        ReflectionTestUtils.setField(preference, "user", student);
        ReflectionTestUtils.setField(preference, "daysOfWeek",
                "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY");
        ReflectionTestUtils.setField(preference, "startTime", LocalTime.of(18, 0));
        ReflectionTestUtils.setField(preference, "lessonsPerDay", 2);
        when(preferences.findByUser_Id(1L)).thenReturn(Optional.of(preference));

        // Ручное событие занимает начало вечера, поэтому автоматические занятия должны сдвинуться.
        UserScheduleEntry manual = new UserScheduleEntry();
        manual.setScheduledDate(today);
        manual.setStartTime(LocalTime.of(18, 0));
        manual.setEndTime(LocalTime.of(18, 45));
        manual.setEnabled(true);
        manual.setGenerated(false);
        when(entries.findAllByUser_IdOrderByScheduledDateAscStartTimeAsc(1L))
                .thenReturn(List.of(manual));

        service.rebuildForPreferenceChange(student);

        ArgumentCaptor<UserScheduleEntry> captor = ArgumentCaptor.forClass(UserScheduleEntry.class);
        verify(entries, atLeastOnce()).save(captor.capture());
        List<UserScheduleEntry> saved = captor.getAllValues();

        assertEquals(2, saved.size(), "Каждый урок должен быть запланирован один раз");
        assertEquals(today, saved.get(0).getScheduledDate());
        assertEquals(LocalTime.of(18, 45), saved.get(0).getStartTime());
        assertEquals(LocalTime.of(19, 15), saved.get(0).getEndTime());
        assertEquals(LocalTime.of(19, 15), saved.get(1).getStartTime());
        assertTrue(saved.get(0).isGenerated());
    }

    // Создаю курс с нужным идентификатором и названием.
    private Course course(Long id, String title) {
        Course course = new Course();
        ReflectionTestUtils.setField(course, "id", id);
        course.setTitle(title);
        return course;
    }

    // Создаю урок курса с порядковым номером и длительностью.
    private Lesson lesson(Long id, int order, Course course, int minutes) {
        Lesson lesson = new Lesson();
        ReflectionTestUtils.setField(lesson, "id", id);
        lesson.setTitle("Урок " + order);
        lesson.setOrderNumber(order);
        lesson.setDurationMinutes(minutes);
        lesson.setCourse(course);
        return lesson;
    }

    // Выдаю ученику доступ к курсу до указанной даты.
    private void grantAccess(Course course, LocalDate until) {
        UserCourseAccess access = new UserCourseAccess();
        access.setUser(student);
        access.setCourse(course);
        access.setEnabled(true);
        access.setAccessUntil(until);

        List<UserCourseAccess> current = accesses.findByUserId(1L);
        List<UserCourseAccess> updated = new java.util.ArrayList<>(current == null ? List.of() : current);
        updated.add(access);
        when(accesses.findByUserId(1L)).thenReturn(updated);
    }

    // Создаю запись о прогрессе по уроку.
    private LessonProgress progress(Lesson lesson, String status) {
        LessonProgress item = new LessonProgress();
        item.setUser(student);
        item.setLesson(lesson);
        item.setStatus(status);
        return item;
    }

    // Создаю проверенную попытку по заданию урока.
    private AssignmentAttempt attempt(Lesson lesson, boolean correct) {
        Assignment assignment = mock(Assignment.class);
        when(assignment.getLesson()).thenReturn(lesson);

        AssignmentAttempt attempt = mock(AssignmentAttempt.class);
        when(attempt.getAssignment()).thenReturn(assignment);
        when(attempt.getReviewStatus()).thenReturn("NOT_REQUIRED");
        when(attempt.isCorrect()).thenReturn(correct);
        return attempt;
    }
}
