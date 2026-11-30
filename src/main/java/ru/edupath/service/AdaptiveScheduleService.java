
package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.edupath.entity.*;
import ru.edupath.repository.*;
import ru.edupath.util.UserTimeZone;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

// Формирую единый адаптивный план и сохраняю рекомендации в календарь ученика.
@Service
public class AdaptiveScheduleService {

    private final UserCourseAccessRepository accesses;
    private final LessonRepository lessons;
    private final LessonProgressRepository progress;
    private final AssignmentAttemptRepository attempts;
    private final AdaptiveLearningSettingsRepository settingsRepository;
    private final DiagnosticResultRepository diagnostics;
    private final UserSchedulePreferenceRepository preferences;
    private final UserScheduleEntryRepository entries;

    public AdaptiveScheduleService(
            UserCourseAccessRepository accesses,
            LessonRepository lessons,
            LessonProgressRepository progress,
            AssignmentAttemptRepository attempts,
            AdaptiveLearningSettingsRepository settingsRepository,
            DiagnosticResultRepository diagnostics,
            UserSchedulePreferenceRepository preferences,
            UserScheduleEntryRepository entries
    ) {
        this.accesses = accesses;
        this.lessons = lessons;
        this.progress = progress;
        this.attempts = attempts;
        this.settingsRepository = settingsRepository;
        this.diagnostics = diagnostics;
        this.preferences = preferences;
        this.entries = entries;
    }

    // Получаю настройки адаптивного алгоритма.
    private AdaptiveLearningSettings settings() {
        return settingsRepository.findById(1L)
                .orElseGet(AdaptiveLearningSettings::new);
    }

    // Собираю и ранжирую незавершённые уроки по результатам ученика.
    @Transactional(readOnly = true)
    public List<Recommendation> recommendations(User student) {
        LocalDate today = UserTimeZone.today(student);
        AdaptiveLearningSettings config = settings();

        List<UserCourseAccess> activeAccesses =
                accesses.findByUserId(student.getId()).stream()
                        .filter(access -> access.isEnabled()
                                && access.getAccessUntil() != null
                                && !access.getAccessUntil().isBefore(today))
                        .filter(access -> access.getCourse() != null)
                        .toList();

        if (activeAccesses.isEmpty()) {
            return List.of();
        }

        Map<Long, LessonProgress> progressByLesson =
                progress.findByUserId(student.getId()).stream()
                        .filter(item -> item.getLesson() != null)
                        .collect(Collectors.toMap(
                                item -> item.getLesson().getId(),
                                item -> item,
                                (first, second) -> second
                        ));

        Map<Long, List<AssignmentAttempt>> attemptsByLesson =
                attempts.findByUserId(student.getId()).stream()
                        .filter(attempt ->
                                "NOT_REQUIRED".equalsIgnoreCase(attempt.getReviewStatus())
                                        || "CHECKED".equalsIgnoreCase(attempt.getReviewStatus()))
                        .filter(attempt -> attempt.getAssignment() != null
                                && attempt.getAssignment().getLesson() != null)
                        .collect(Collectors.groupingBy(
                                attempt -> attempt.getAssignment()
                                        .getLesson().getId()
                        ));

        DiagnosticResult diagnostic = diagnostics
                .findFirstByUser_IdOrderByCompletedAtDesc(student.getId())
                .orElse(null);

        Long recommendedCourseId = diagnostic == null
                || diagnostic.getRecommendedCourse() == null
                ? null : diagnostic.getRecommendedCourse().getId();

        Long recommendedSectionId = diagnostic == null
                || diagnostic.getSection() == null
                ? null : diagnostic.getSection().getId();

        List<Recommendation> result = new ArrayList<>();

        for (UserCourseAccess access : activeAccesses) {
            Course course = access.getCourse();

            for (Lesson lesson :
                    lessons.findByCourseIdOrderByOrderIndexAsc(course.getId())) {

                LessonProgress lessonProgress =
                        progressByLesson.get(lesson.getId());

                if (lessonProgress != null
                        && "COMPLETED".equalsIgnoreCase(
                        String.valueOf(lessonProgress.getStatus()))) {
                    continue;
                }

                List<AssignmentAttempt> lessonAttempts =
                        attemptsByLesson.getOrDefault(lesson.getId(), List.of());

                int count = Math.min(
                        Math.max(0, config.getRecentAttemptsCount()),
                        lessonAttempts.size()
                );

                int errors = 0;
                for (int i = 0; i < count; i++) {
                    if (!lessonAttempts.get(i).isCorrect()) {
                        errors++;
                    }
                }

                boolean review = count >= config.getMinimumAttemptsForReview()
                        && count > 0
                        && errors * 100.0 / count
                        >= config.getReviewErrorPercent();

                boolean inProgress = lessonProgress != null
                        && "IN_PROGRESS".equalsIgnoreCase(
                        String.valueOf(lessonProgress.getStatus()));

                String type = review ? "REVIEW"
                        : inProgress ? "CONTINUE" : "NEW";

                String reason = review
                        ? "Рекомендуется повторить материал: "
                        + errors + " ошибок из " + count
                        + " последних попыток"
                        : inProgress
                        ? "Продолжите начатый урок"
                        : "Следующий урок по учебному пути";

                int priority = review ? 0 : inProgress ? 1 : 2;

                int diagnosticPriority =
                        recommendedCourseId != null
                                && recommendedCourseId.equals(course.getId())
                                ? 0
                                : recommendedSectionId != null
                                && course.getSection() != null
                                && recommendedSectionId.equals(
                                course.getSection().getId())
                                ? 1 : 2;

                result.add(new Recommendation(
                        course, lesson, access.getAccessUntil(),
                        type, reason, priority, diagnosticPriority,
                        count, errors
                ));
            }
        }

        result.sort(
                Comparator.comparingInt(Recommendation::priority)
                        .thenComparingInt(Recommendation::diagnosticPriority)
                        .thenComparingInt(item ->
                                item.lesson().getOrderNumber())
        );

        return result;
    }

    // Пересчитываю будущую часть расписания после учебной активности.
    @Transactional
    public void rebuildIfConfigured(User student) {
        rebuildSchedule(student, true, null);
    }

    // Полностью обновляю будущую автоматически созданную часть после изменения предпочтений.
    @Transactional
    public void rebuildForPreferenceChange(User student) {
        rebuildSchedule(student, true, null);
    }

    // Проверяю, не осталось ли в прошлом незавершённое автоматически запланированное занятие.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void rebuildIfOverdue(User student) {
        if (student == null || student.getId() == null) {
            return;
        }

        LocalDate today = UserTimeZone.today(student);
        LocalTime now = LocalTime.now(UserTimeZone.zoneId(student));

        List<UserScheduleEntry> allEntries =
                entries.findAllByUser_IdOrderByScheduledDateAscStartTimeAsc(
                        student.getId()
                );

        Map<Long, LessonProgress> progressByLesson =
                progress.findByUserId(student.getId()).stream()
                        .filter(item -> item.getLesson() != null)
                        .collect(Collectors.toMap(
                                item -> item.getLesson().getId(),
                                item -> item,
                                (first, second) -> second
                        ));

        // Нахожу самое раннее пропущенное занятие, которое ещё не завершено.
        UserScheduleEntry overdueEntry = allEntries.stream()
                .filter(UserScheduleEntry::isEnabled)
                .filter(UserScheduleEntry::isGenerated)
                .filter(entry -> entry.getScheduledDate() != null
                        && (entry.getScheduledDate().isBefore(today)
                        || (entry.getScheduledDate().equals(today)
                        && entry.getEndTime() != null
                        && !entry.getEndTime().isAfter(now))))
                .filter(entry -> entry.getLesson() != null
                        && entry.getLesson().getId() != null)
                .filter(entry -> {
                    LessonProgress lessonProgress =
                            progressByLesson.get(entry.getLesson().getId());

                    return lessonProgress == null
                            || !"COMPLETED".equalsIgnoreCase(
                            String.valueOf(lessonProgress.getStatus()));
                })
                .findFirst()
                .orElse(null);

        if (overdueEntry == null) {
            return;
        }

        Long overdueLessonId = overdueEntry.getLesson().getId();

        // Не пересчитываю расписание повторно, если пропущенный урок уже стоит первым.
        UserScheduleEntry firstFutureLesson = allEntries.stream()
                .filter(UserScheduleEntry::isEnabled)
                .filter(UserScheduleEntry::isGenerated)
                .filter(entry -> entry.getScheduledDate() != null
                        && (entry.getScheduledDate().isAfter(today)
                        || (entry.getScheduledDate().equals(today)
                        && entry.getEndTime() != null
                        && entry.getEndTime().isAfter(now))))
                .filter(entry -> entry.getLesson() != null)
                .findFirst()
                .orElse(null);

        if (firstFutureLesson != null
                && Objects.equals(
                firstFutureLesson.getLesson().getId(),
                overdueLessonId)) {
            return;
        }

        // Проверяю, что у ученика ещё есть действующий доступ к пропущенному уроку.
        boolean lessonAvailable = recommendations(student).stream()
                .anyMatch(item -> item.lesson() != null
                        && Objects.equals(
                        item.lesson().getId(),
                        overdueLessonId));

        if (!lessonAvailable) {
            return;
        }

        rebuildSchedule(student, true, overdueLessonId);
    }

    // Формирую расписание с учётом предпочтений ученика и занятых интервалов.
    private void rebuildSchedule(
            User student,
            boolean forceRebuild,
            Long prioritizedLessonId
    ) {
        if (student == null || student.getId() == null) {
            return;
        }

        UserSchedulePreference preference = preferences
                .findByUser_Id(student.getId())
                .orElse(null);

        if (preference == null
                || preference.getDaysOfWeek() == null
                || preference.getDaysOfWeek().isBlank()) {
            return;
        }

        Set<DayOfWeek> selectedDays = new HashSet<>();
        try {
            Arrays.stream(preference.getDaysOfWeek().split(","))
                    .filter(value -> !value.isBlank())
                    .map(String::trim)
                    .map(DayOfWeek::valueOf)
                    .forEach(selectedDays::add);
        } catch (IllegalArgumentException exception) {
            return;
        }

        if (selectedDays.isEmpty()) {
            return;
        }

        LocalDate today = UserTimeZone.today(student);

        // Получаю именно сохранённые настройки администратора.
        AdaptiveLearningSettings config = settingsRepository.findById(1L)
                .orElse(null);

        if (config != null && config.isWeekdaysOnly()) {
            selectedDays.remove(DayOfWeek.SATURDAY);
            selectedDays.remove(DayOfWeek.SUNDAY);
        }

        if (selectedDays.isEmpty()) {
            return;
        }

                List<Recommendation> candidates =
                new ArrayList<>(recommendations(student));

        if (candidates.isEmpty()) {
            return;
        }

// Удаляю только будущие автоматически созданные занятия.
        if (forceRebuild) {
            entries.deleteAllByUser_IdAndGeneratedTrueAndScheduledDateGreaterThanEqual(
                    student.getId(), today
            );
        }

        List<UserScheduleEntry> occupiedEntries = new ArrayList<>(
                entries.findAllByUser_IdOrderByScheduledDateAscStartTimeAsc(
                        student.getId()
                )
        );



        // Ставлю пропущенный незавершённый урок первым в новой очереди.
        if (prioritizedLessonId != null) {
            for (int i = 0; i < candidates.size(); i++) {
                Recommendation candidate = candidates.get(i);

                if (candidate.lesson() != null
                        && Objects.equals(
                        candidate.lesson().getId(),
                        prioritizedLessonId)) {
                    candidates.remove(i);
                    candidates.add(0, candidate);
                    break;
                }
            }
        }

        // Сохраняю выбранное учеником время, используя настройки администратора как резерв.
        LocalTime startTime = preference.getStartTime() != null
                ? preference.getStartTime()
                : config != null && config.getStartTime() != null
                ? config.getStartTime()
                : LocalTime.of(18, 0);

        int lessonsPerDay = Math.max(
                1,
                Math.min(5, preference.getLessonsPerDay() == null
                        ? 1 : preference.getLessonsPerDay())
        );

        int fallbackDuration = config != null
                ? Math.max(1, config.getRecommendedMinutes())
                : 40;

        // Ограничиваю количество занятий в неделю только при наличии настройки.
        int weeklyLimit = config != null
                ? Math.max(1, config.getRecommendationsPerWeek())
                : Integer.MAX_VALUE;

        // Не дублирую уроки, уже находящиеся в будущей части расписания.
        Set<Long> scheduledLessonIds = new HashSet<>();
        for (UserScheduleEntry entry : occupiedEntries) {
            if (entry.isGenerated()
                    && entry.getScheduledDate() != null
                    && !entry.getScheduledDate().isBefore(today)
                    && entry.getLesson() != null
                    && entry.getLesson().getId() != null) {
                scheduledLessonIds.add(entry.getLesson().getId());
            }
        }

        int candidateIndex = 0;
        LocalDate date = today;

        // Не создаю занятие на сегодня, если выбранное время уже прошло.
        if (!startTime.isAfter(LocalTime.now(UserTimeZone.zoneId(student)))) {
            date = date.plusDays(1);
        }

        LocalDate limit = today.plusDays(730);

        while (candidateIndex < candidates.size() && !date.isAfter(limit)) {
            if (!selectedDays.contains(date.getDayOfWeek())) {
                date = date.plusDays(1);
                continue;
            }

            LocalDate weekStart = date.with(
                    TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
            );
            LocalDate weekEnd = weekStart.plusDays(6);

            // Считаю только будущие занятия этой недели.
            int scheduledThisWeek = 0;
            for (UserScheduleEntry entry : occupiedEntries) {
                if (entry.isGenerated()
                        && entry.getScheduledDate() != null
                        && !entry.getScheduledDate().isBefore(today)
                        && !entry.getScheduledDate().isBefore(weekStart)
                        && !entry.getScheduledDate().isAfter(weekEnd)) {
                    scheduledThisWeek++;
                }
            }

            if (scheduledThisWeek >= weeklyLimit) {
                date = date.plusDays(1);
                continue;
            }

            int createdToday = 0;
            LocalTime currentTime = startTime;

            while (createdToday < lessonsPerDay
                    && scheduledThisWeek < weeklyLimit
                    && candidateIndex < candidates.size()) {

                Recommendation candidate = candidates.get(candidateIndex);

                if (candidate.lesson() == null || candidate.course() == null) {
                    candidateIndex++;
                    continue;
                }

                Long lessonId = candidate.lesson().getId();

                if (lessonId != null && scheduledLessonIds.contains(lessonId)) {
                    candidateIndex++;
                    continue;
                }

                if (candidate.accessUntil() != null
                        && date.isAfter(candidate.accessUntil())) {
                    candidateIndex++;
                    continue;
                }

                Integer configuredDuration =
                        candidate.lesson().getDurationMinutes();

                int duration = configuredDuration == null || configuredDuration < 1
                        ? fallbackDuration
                        : configuredDuration;

                if (duration > 24 * 60) {
                    candidateIndex++;
                    continue;
                }

                // Ищу свободный интервал без пересечений с другими событиями.
                LocalTime availableTime = findAvailableStart(
                        date, currentTime, duration, occupiedEntries
                );

                if (availableTime == null) {
                    break;
                }

                UserScheduleEntry entry = new UserScheduleEntry();
                entry.setUser(student);
                entry.setCourse(candidate.course());
                entry.setLesson(candidate.lesson());
                entry.setTitle(candidate.course().getTitle()
                        + " — " + candidate.lesson().getTitle());
                entry.setDescription(candidate.reason());
                entry.setScheduledDate(date);
                entry.setStartTime(availableTime);
                entry.setEndTime(availableTime.plusMinutes(duration));
                entry.setType(candidate.type());
                entry.setReason(candidate.reason());
                entry.setEnabled(true);
                entry.setGenerated(true);

                UserScheduleEntry savedEntry = entries.save(entry);
                occupiedEntries.add(savedEntry);

                if (lessonId != null) {
                    scheduledLessonIds.add(lessonId);
                }

                candidateIndex++;
                createdToday++;
                scheduledThisWeek++;
                currentTime = availableTime.plusMinutes(duration);
            }

            date = date.plusDays(1);
        }
    }

    // Подбираю ближайшее свободное время с учётом всех включённых событий дня.
    private LocalTime findAvailableStart(
            LocalDate date,
            LocalTime requestedStart,
            int duration,
            List<UserScheduleEntry> occupiedEntries
    ) {
        LocalTime candidateStart = requestedStart;

        while (true) {
            LocalTime candidateEnd;
            try {
                candidateEnd = candidateStart.plusMinutes(duration);
            } catch (RuntimeException exception) {
                return null;
            }

            if (!candidateEnd.isAfter(candidateStart)
                    || candidateEnd.equals(LocalTime.MIDNIGHT)
                    || candidateEnd.isBefore(candidateStart)) {
                return null;
            }

            boolean shifted = false;

            for (UserScheduleEntry occupied : occupiedEntries) {
                if (!occupied.isEnabled()
                        || occupied.getScheduledDate() == null
                        || !date.equals(occupied.getScheduledDate())) {
                    continue;
                }

                // Событие без времени считаю занятым днём.
                if (occupied.getStartTime() == null
                        || occupied.getEndTime() == null) {
                    return null;
                }

                boolean overlaps =
                        candidateStart.isBefore(occupied.getEndTime())
                                && candidateEnd.isAfter(occupied.getStartTime());

                if (overlaps) {
                    if (!occupied.getEndTime().isAfter(candidateStart)) {
                        continue;
                    }

                    candidateStart = occupied.getEndTime();
                    shifted = true;
                    break;
                }
            }

            if (!shifted) {
                return candidateEnd.isAfter(candidateStart)
                        && !candidateEnd.equals(LocalTime.MIDNIGHT)
                        ? candidateStart : null;
            }
        }
    }

    public record Recommendation(
            Course course,
            Lesson lesson,
            LocalDate accessUntil,
            String type,
            String reason,
            int priority,
            int diagnosticPriority,
            int recentAttempts,
            int recentErrors
    ) {
    }
}
