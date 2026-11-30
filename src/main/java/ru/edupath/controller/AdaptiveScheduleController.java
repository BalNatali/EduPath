package ru.edupath.controller;

import ru.edupath.entity.AdaptiveLearningSettings;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.AdaptiveLearningSettingsRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AdaptiveScheduleService;
import ru.edupath.util.UserTimeZone;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// Формирую адаптивный учебный путь на основании назначений, диагностики и результатов ученика.

@RestController
@RequestMapping("/api/profile")
public class AdaptiveScheduleController {

    private static final LocalTime DEFAULT_START = LocalTime.of(18, 0);

    private final UserRepository userRepository;
    private final AdaptiveLearningSettingsRepository settingsRepository;
    private final AdaptiveScheduleService adaptiveScheduleService;

    public AdaptiveScheduleController(
            UserRepository userRepository,
            AdaptiveLearningSettingsRepository settingsRepository,
            AdaptiveScheduleService adaptiveScheduleService
    ) {
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.adaptiveScheduleService = adaptiveScheduleService;
    }

    // Получаю адаптивный план текущего ученика.
    @GetMapping("/adaptive-schedule")
    @Transactional(readOnly = true)
    public List<AdaptivePlanItem> myAdaptiveSchedule(
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        checkStudentRole(user);
        return buildPlan(user);
    }

    // Получаю адаптивный план ребёнка для родительского кабинета.
    @GetMapping("/children/{studentId}/adaptive-schedule")
    @Transactional(readOnly = true)
    public List<AdaptivePlanItem> childAdaptiveSchedule(
            Authentication authentication,
            @PathVariable Long studentId
    ) {
        User parent = currentUser(authentication);
        User child = childForParent(parent, studentId);
        checkStudentRole(child);
        return buildPlan(child);
    }

    // Определяю пользователя по текущей авторизации.
    private User currentUser(Authentication authentication) {
        if (authentication == null
                || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо авторизоваться"
            );
        }

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));
    }

    // Проверяю, что родитель запрашивает данные только своего ребёнка.
    private User childForParent(User parent, Long studentId) {
        if (parent.getRole() != UserRole.PARENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Доступ разрешён только родителю"
            );
        }

        User child = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ученик не найден"
                ));

        boolean linked = child.getParent() != null
                && Objects.equals(
                child.getParent().getId(),
                parent.getId()
        );

        if (!linked) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Этот ученик не привязан к вашему аккаунту"
            );
        }

        return child;
    }

    // Проверяю, что учебный путь запрашивает ученик.
    private void checkStudentRole(User user) {
        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Учебный путь доступен ученикам"
            );
        }
    }

    // Получаю рекомендацию следующего курса и урока.
    @GetMapping("/next-course")
    @Transactional(readOnly = true)
    public CourseRecommendation myNextCourse(
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        checkStudentRole(user);
        return recommendNextCourse(user);
    }

    // Получаю рекомендацию следующего курса и урока ребёнка.
    @GetMapping("/children/{studentId}/next-course")
    @Transactional(readOnly = true)
    public CourseRecommendation childNextCourse(
            Authentication authentication,
            @PathVariable Long studentId
    ) {
        User parent = currentUser(authentication);
        User child = childForParent(parent, studentId);
        checkStudentRole(child);
        return recommendNextCourse(child);
    }

    // Получаю первую рекомендацию из единого адаптивного алгоритма.
    private CourseRecommendation recommendNextCourse(User student) {
        return adaptiveScheduleService.recommendations(student).stream()
                .findFirst()
                .map(item -> new CourseRecommendation(
                        item.course().getId(),
                        item.course().getTitle(),
                        item.lesson().getId(),
                        item.lesson().getTitle(),
                        item.type(),
                        item.reason(),
                        item.recentAttempts(),
                        item.recentErrors()
                ))
                .orElse(null);
    }

    // Формирую адаптивный план через единый алгоритм рекомендаций.
    private List<AdaptivePlanItem> buildPlan(User student) {
        AdaptiveLearningSettings settings = settingsRepository
                .findById(1L)
                .orElseGet(AdaptiveLearningSettings::new);

        List<AdaptiveScheduleService.Recommendation> recommendations =
                adaptiveScheduleService.recommendations(student);

        int limit = Math.max(1, settings.getRecommendationsPerWeek());
        int minutes = Math.max(1, settings.getRecommendedMinutes());
        LocalTime startTime = settings.getStartTime() == null
                ? DEFAULT_START : settings.getStartTime();
        LocalTime endTime = startTime.plusMinutes(minutes);

        List<AdaptivePlanItem> plan = new ArrayList<>();
        LocalDate date = UserTimeZone.today(student);
        int candidateIndex = 0;
        int dayOffset = 0;

        // Распределяю рекомендации по датам и учитываю срок доступа к курсу.
        while (plan.size() < limit
                && candidateIndex < recommendations.size()
                && dayOffset <= 730) {

            LocalDate scheduledDate = date.plusDays(dayOffset++);
            boolean weekend = scheduledDate.getDayOfWeek() == DayOfWeek.SATURDAY
                    || scheduledDate.getDayOfWeek() == DayOfWeek.SUNDAY;

            if (settings.isWeekdaysOnly() && weekend) {
                continue;
            }

            AdaptiveScheduleService.Recommendation candidate =
                    recommendations.get(candidateIndex++);

            if (candidate.accessUntil() != null
                    && scheduledDate.isAfter(candidate.accessUntil())) {
                continue;
            }

            plan.add(new AdaptivePlanItem(
                    (long) plan.size() + 1,
                    scheduledDate,
                    startTime,
                    endTime,
                    candidate.type(),
                    candidate.reason(),
                    minutes,
                    candidate.course().getId(),
                    candidate.course().getTitle(),
                    candidate.lesson().getId(),
                    candidate.lesson().getTitle(),
                    candidate.recentAttempts(),
                    candidate.recentErrors()
            ));
        }

        return plan;
    }


    public record CourseRecommendation(
            Long courseId,
            String courseTitle,
            Long lessonId,
            String lessonTitle,
            String type,
            String reason,
            int recentAttempts,
            int recentErrors
    ) {
    }

    public record AdaptivePlanItem(
            Long id,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            String type,
            String reason,
            int recommendedMinutes,
            Long courseId,
            String courseTitle,
            Long lessonId,
            String lessonTitle,
            int recentAttempts,
            int recentErrors
    ) {
    }
}