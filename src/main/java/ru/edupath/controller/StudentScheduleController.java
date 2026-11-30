package ru.edupath.controller;


import ru.edupath.service.AdaptiveScheduleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.*;
import ru.edupath.repository.*;
import ru.edupath.util.UserTimeZone;

import java.time.*;
import java.util.*;

// Управляю предпочтениями ученика и его личными событиями расписания.
@RestController
@RequestMapping("/api/profile")
public class StudentScheduleController {
    private final UserRepository users;
    private final UserSchedulePreferenceRepository preferences;
    private final UserScheduleHistoryRepository scheduleHistory;
    private final GamificationProfileRepository gamificationProfiles;
    private final UserScheduleEntryRepository entries;
    private final UserCourseAccessRepository accesses;
    private final AdaptiveScheduleService adaptiveScheduleService;
    public StudentScheduleController(
            UserRepository users,
            UserSchedulePreferenceRepository preferences,
            UserScheduleHistoryRepository scheduleHistory,
            GamificationProfileRepository gamificationProfiles,
            UserScheduleEntryRepository entries,
            UserCourseAccessRepository accesses,
            AdaptiveScheduleService adaptiveScheduleService
    ) {
        this.users = users;
        this.preferences = preferences;
        this.scheduleHistory = scheduleHistory;
        this.gamificationProfiles = gamificationProfiles;
        this.entries = entries;
        this.accesses = accesses;
        this.adaptiveScheduleService = adaptiveScheduleService;
    }

    // Получаю текущего ученика и проверяю его права.
    private User currentStudent(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        User user = users.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Настраивать расписание может ученик"
            );
        }

        return user;
    }

    // Получаю сохранённые предпочтения расписания.
    @GetMapping("/schedule-preferences")
    @Transactional(readOnly = true)
    public PreferenceResponse getPreferences(Authentication auth) {
        User user = currentStudent(auth);

        return preferences.findByUser_Id(user.getId())
                .map(value -> new PreferenceResponse(
                        Arrays.stream(value.getDaysOfWeek().split(","))
                                .filter(s -> !s.isBlank())
                                .map(DayOfWeek::valueOf)
                                .toList(),
                        value.getStartTime(),
                        value.getLessonsPerDay() == null ? 1 : value.getLessonsPerDay()
                ))
                .orElseGet(() -> new PreferenceResponse(
                        List.of(),
                        LocalTime.of(18, 0),
                        1
                ));
    }

    // Сохраняю предпочтения и историю изменений расписания.
    @PutMapping("/schedule-preferences")
    @Transactional
    public PreferenceResponse savePreferences(
            @Valid @RequestBody PreferenceRequest request,
            Authentication auth
    ) {
        User user = currentStudent(auth);

        if (request.days().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выберите хотя бы один день недели"
            );
        }

        if (request.lessonsPerDay() == null
                || request.lessonsPerDay() < 1
                || request.lessonsPerDay() > 5) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Количество уроков в день должно быть от 1 до 5"
            );
        }

        String days = request.days().stream()
                .distinct()
                .sorted()
                .map(Enum::name)
                .reduce((a, b) -> a + "," + b)
                .orElseThrow();

        UserSchedulePreference preference = preferences
                .findByUser_Id(user.getId())
                .orElseGet(UserSchedulePreference::new);

        // Сохраняю историю до изменения текущих предпочтений.
        saveScheduleHistory(
                user,
                preference.getDaysOfWeek(),
                days
        );

        preference.setUser(user);
        preference.setDaysOfWeek(days);
        preference.setStartTime(request.startTime());
        preference.setLessonsPerDay(request.lessonsPerDay());
        preferences.save(preference);

        adaptiveScheduleService.rebuildForPreferenceChange(user);

        return new PreferenceResponse(
                request.days().stream().distinct().sorted().toList(),
                request.startTime(),
                request.lessonsPerDay()
        );
    }

    // Фиксирую новую версию расписания, не изменяя историю прошлых дней.
    private void saveScheduleHistory(
            User user,
            String previousDays,
            String newDays
    ) {
        LocalDate today = UserTimeZone.today(user);

        List<UserScheduleHistory> history =
                scheduleHistory.findAllByUser_IdOrderByEffectiveFromAsc(
                        user.getId()
                );

        // Получаю дату последней учебной активности ученика.
        LocalDate lastActivityDate = gamificationProfiles
                .findByUser_Id(user.getId())
                .map(GamificationProfile::getLastActivityDate)
                .orElse(null);

        // При первой записи сохраняю прежнее расписание
        // только после последней активности ученика.
        if (history.isEmpty()
                && previousDays != null
                && !previousDays.isBlank()) {

            LocalDate previousEffectiveFrom =
                    lastActivityDate == null
                            ? today
                            : lastActivityDate.plusDays(1);

            if (previousEffectiveFrom.isBefore(today)) {
                UserScheduleHistory previous = new UserScheduleHistory();
                previous.setUser(user);
                previous.setDaysOfWeek(previousDays);
                previous.setEffectiveFrom(previousEffectiveFrom);

                history.add(scheduleHistory.save(previous));
            }
        }

        // Если расписание уже меняли сегодня,
        // обновляю сегодняшнюю запись вместо создания дубликата.
        Optional<UserScheduleHistory> todayRecord = history.stream()
                .filter(item -> today.equals(item.getEffectiveFrom()))
                .findFirst();

        if (todayRecord.isPresent()) {
            UserScheduleHistory record = todayRecord.get();
            record.setDaysOfWeek(newDays);
            scheduleHistory.save(record);
            return;
        }

        // Новое расписание начинает действовать с сегодняшнего дня.
        UserScheduleHistory record = new UserScheduleHistory();
        record.setUser(user);
        record.setDaysOfWeek(newDays);
        record.setEffectiveFrom(today);

        scheduleHistory.save(record);
    }

    // Распределяю незавершённые уроки по выбранным дням и чередую курсы.


    // Добавляю личное событие или занятие по выбранному курсу.
    @PostMapping("/schedule-events")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ScheduleEventResponse createEvent(
            @Valid @RequestBody ScheduleEventRequest request,
            Authentication auth
    ) {
        User user = currentStudent(auth);

        if (request.endTime() != null
                && !request.endTime().isAfter(request.startTime())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Время окончания должно быть позже начала"
            );
        }

        UserScheduleEntry entry = new UserScheduleEntry();

        entry.setUser(user);
        entry.setTitle(request.title().trim());

        entry.setDescription(
                request.description() == null
                        ? null
                        : request.description().trim()
        );

        entry.setScheduledDate(request.date());
        entry.setStartTime(request.startTime());
        entry.setEndTime(request.endTime());
        entry.setEnabled(true);
        entry.setGenerated(false);

        if (request.courseId() != null) {

            UserCourseAccess access = accesses
                    .findByUser_IdAndCourse_Id(
                            user.getId(),
                            request.courseId()
                    )
                    .filter(a ->
                            a.isEnabled()
                                    && a.getAccessUntil() != null
                                    && !a.getAccessUntil().isBefore(
                                    UserTimeZone.today(user)
                            )
                    )
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Нет активного доступа к выбранному курсу"
                    ));

            entry.setCourse(access.getCourse());
        }

        UserScheduleEntry saved = entries.save(entry);

        return toEvent(saved);
    }

    // Удаляю личное событие ученика.
    @DeleteMapping("/schedule-events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteEvent(
            @PathVariable Long id,
            Authentication auth
    ) {
        User user = currentStudent(auth);

        UserScheduleEntry entry = entries
                .findByIdAndUser_Id(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Событие не найдено"
                ));

        if (entry.isGenerated()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Автоматическое занятие нельзя удалить отдельно. Измени предпочтения расписания."
            );
        }

        entries.delete(entry);
    }

    // Преобразую событие расписания в ответ API.
    private ScheduleEventResponse toEvent(UserScheduleEntry entry) {
        return new ScheduleEventResponse(
                entry.getId(),
                entry.getTitle(),
                entry.getDescription(),
                entry.getScheduledDate(),
                entry.getStartTime(),
                entry.getEndTime(),
                entry.getCourse() == null
                        ? null
                        : entry.getCourse().getId(),
                entry.getLesson() == null
                        ? null
                        : entry.getLesson().getId(),
                entry.isGenerated()
        );
    }

    public record PreferenceRequest(
            @NotEmpty List<DayOfWeek> days,
            @NotNull LocalTime startTime,
            @NotNull @Min(1) @Max(5) Integer lessonsPerDay
    ) {}

    public record PreferenceResponse(
            List<DayOfWeek> days,
            LocalTime startTime,
            Integer lessonsPerDay
    ) {}

    public record ScheduleEventRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            @NotNull LocalDate date,
            @NotNull LocalTime startTime,
            LocalTime endTime,
            Long courseId
    ) {}

    public record ScheduleEventResponse(
            Long id,
            String title,
            String description,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            Long courseId,
            Long lessonId,
            boolean generated
    ) {}

}